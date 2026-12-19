package fltk

import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import scala.concurrent.ExecutionContext
import scala.scalanative.meta.LinktimeInfo
import scala.scalanative.runtime.{fromRawPtr, Intrinsics}
import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*
import scala.util.control.NonFatal

import fltk.sys.fl

final class NotOnGuiThreadException(msg: String) extends IllegalStateException(msg)

/** The application: FLTK initialisation, the event loop and the GUI thread.
  *
  * GUI rule #1: FLTK is single-threaded. Everything touching widgets must run
  * on ONE thread, the GUI thread (on macOS it must be the process' main
  * thread). It's the thread that first uses FLTK; `fltk` checks every call.
  *
  * Other threads talk to the GUI by queueing work with [[App.execute]]
  * (thread-safe): the task is queued and FLTK's event loop is woken up to run
  * it. That's also how the cats-effect layer works (`evalOn(App.executionContext)`).
  */
object App extends AppExtras:
  @volatile private var guiThread: Thread | Null = null
  @volatile private var quitRequested            = false

  private val tasks       = ConcurrentLinkedQueue[Runnable]()
  private val wakePending = AtomicBoolean(false)

  /** Initialises FLTK. The calling thread becomes the GUI thread. Called
    * automatically by the first widget or `run`; idempotent.
    *
    * It takes FLTK's lock (`Fl::lock()`, which enables thread support) once.
    * Don't call `fltk.sys.fl.Fl_lock()` on the GUI thread yourself after this:
    * the lock is recursive and `Fl::wait` releases it only once, so a second
    * hold is never released while the GUI sleeps and other threads that lock
    * it wait forever.
    */
  def init(): Unit = synchronized {
    if guiThread == null then
      fl.Fl_init_all()
      fltk.sys.image.Fl_register_images()
      fl.Fl_lock() // enables FLTK's thread support (Fl_awake from other threads)
      fl.Fl_open_display()
      fl.Fl_add_check(drainCheck, null) // see "running work on the GUI" below
      guiThread = Thread.currentThread()
  }

  def isGuiThread: Boolean = guiThread eq Thread.currentThread()

  /** After a window goes away: if none is left, wake the event loop. On
    * macOS `Fl::wait` runs due timers first and then sleeps until the next
    * event; a window going away is not an event, so a timer callback that
    * hides the last window would leave `run()` asleep forever (FINDINGS 1.10).
    */
  private[fltk] def wakeIfNoWindows(): Unit =
    if isGuiThread && fl.Fl_first_window() == null then fl.Fl_awake()

  private[fltk] def checkThread(): Unit =
    val t = guiThread
    if t == null then init()
    else if t ne Thread.currentThread() then
      throw NotOnGuiThreadException(
        s"FLTK used from thread '${Thread.currentThread().getName}', but the GUI thread is " +
          s"'${t.getName}'. Use App.execute (or the fltk-effect layer) from other threads."
      )

  // ---------------------------------------------------------- event loop ----

  /** Runs the event loop until the last window is closed, [[quit]] is
    * called, or the program is asked to quit (macOS Quit, which leaves FLTK's
    * `program_should_quit` flag set). Like FLTK's `Fl::run()`.
    */
  def run(): Unit = loop(untilNoWindows = true)

  /** Runs the event loop until [[quit]] is called, even with no windows, or
    * until the program is asked to quit (macOS Quit, `Fl::program_should_quit`).
    */
  def runUntilQuit(): Unit = loop(untilNoWindows = false)

  /** Thread-safe. Makes `run`/`runUntilQuit` return. */
  def quit(): Unit =
    quitRequested = true
    if guiThread != null then fl.Fl_awake()

  /** For hand-written event loops (Rust's `app::wait()`): runs queued
    * [[execute]] tasks, waits for an event, a timer or a wake-up and handles
    * it. False (without waiting) once no window is shown or [[quit]] was
    * called: `while App.waitEvent() do ...` (`wait` is taken by `Object.wait`).
    */
  def waitEvent(): Boolean =
    checkThread()
    def goOn = !quitRequested && fl.Fl_should_program_quit() == 0 && fl.Fl_first_window() != null
    loopDrain()
    val more = goOn && { fl.Fl_wait_for(Forever); loopDrain(); goOn }
    if !more then quitRequested = false
    more

  /** Processes pending events without blocking. GUI thread only. */
  def check(): Unit =
    checkThread()
    val _ = fl.Fl_check()

  private final val Forever = 1e20 // FLTK's own FOREVER

  private def loop(untilNoWindows: Boolean): Unit =
    checkThread()
    // Fl::program_should_quit is set by the macOS Quit menu item (Cmd-Q)
    // once every window accepted FL_CLOSE (Fl_cocoa.mm:1611-1627). FLTK's
    // own recommended loop stops on it; runUntilQuit ignored it (FINDINGS 1.12).
    def keepGoing = !quitRequested && fl.Fl_should_program_quit() == 0 &&
      !(untilNoWindows && fl.Fl_first_window() == null)
    try
      while keepGoing do
        loopDrain()
        // @blocking: sleeps until an event, a timer or a wake-up. Not
        // `Fl_wait()`: that one returns at once while no window is shown
        // (`if (!Fl_X::first) return 0;` in Fl.cxx) and the loop would spin.
        if keepGoing then fl.Fl_wait_for(Forever)
      loopDrain()
    finally quitRequested = false

  // ----------------------------------------------- running work on the GUI --
  //
  // Queued tasks run in two places, both on the GUI thread:
  //  1. our own loop above, in between waits: tasks run outside of any FLTK
  //     callback, so a task may itself run a nested event loop (a modal
  //     dialog);
  //  2. an FLTK "check" callback, which FLTK calls at the start of every wait,
  //     so while a nested loop runs (e.g. that dialog), tasks keep flowing.
  // `Fl_awake()` interrupts whichever wait is sleeping.

  /** Thread-safe: runs `task` on the GUI thread, soon. */
  def execute(task: Runnable): Unit =
    tasks.add(task)
    // One pending wake-up is enough for any number of tasks. Before init
    // there's no event loop to wake: `loop` drains the queue when it starts.
    if guiThread != null && wakePending.compareAndSet(false, true) then fl.Fl_awake()

  /** [[execute]] as an `ExecutionContext` (what cats-effect's `evalOn` takes). */
  val executionContext: ExecutionContext = new ExecutionContext:
    def execute(r: Runnable): Unit         = App.execute(r)
    def reportFailure(t: Throwable): Unit  = App.reportError(t)

  private var loopDraining = false // GUI thread only

  private def loopDrain(): Unit =
    loopDraining = true
    try drain()
    finally loopDraining = false

  // Only drain when a nested loop is running: started by a task we're running
  // (loopDraining) or by a widget callback (depth > 0). The checks run at the
  // start of our own top-level wait are skipped: our loop drains right after.
  // Called by FLTK: nothing may unwind into C. drain() reports non-fatal errors
  // per task; noUnwind stops fatal ones (without counting as a callback, so
  // deleting widgets from these tasks isn't deferred).
  //
  // FLTK runs checks first and then sleeps (Fl_Darwin_System_Driver::wait:
  // Fl_System_Driver::wait, then do_queued_events). A task run here may end
  // the nested loop (hide a modal dialog), but that loop only looks again
  // after the sleep: with nothing else to wake it, it slept forever (the fp
  // fltktest/message hung on its last dialog). So wake it if a task ran.
  private val drainCheck: CFuncPtr1[Ptr[Byte], Unit] = CFuncPtr1.fromScalaFunction { (_: Ptr[Byte]) =>
    Callbacks.noUnwind(
      if (App.loopDraining || Callbacks.depth > 0) && App.drain() > 0 then fl.Fl_awake()
    )
  }

  /** Runs the queued tasks; returns how many ran. */
  private def drain(): Int =
    var ran  = 0
    var more = true
    while more do
      // Clear the flag before EVERY poll, so a drain only ends after an empty
      // poll made with the flag cleared: any task added after that sets it
      // and wakes us. (Clearing it once at the start loses wake-ups when a
      // task's nested event loop consumes the wake-up.)
      wakePending.set(false)
      val task = tasks.poll()
      if task == null then more = false
      else
        ran += 1
        // macOS: tasks run outside Fl::wait, so outside the autorelease pool
        // FLTK keeps around event handling. Cocoa objects autoreleased by a
        // task (showing, hiding, deleting windows) would never be freed:
        // about 0.5 MB per window shown and deleted (docs/FINDINGS.md 1.11).
        val pool = if LinktimeInfo.isMac then ObjC.objc_autoreleasePoolPush() else null
        try task.run()
        catch case NonFatal(t) => reportError(t)
        finally if LinktimeInfo.isMac then ObjC.objc_autoreleasePoolPop(pool)
    ran

  // ------------------------------------------------------------ errors ----

  /** What happens to exceptions thrown by Scala code FLTK calls (callbacks,
    * handlers, timers, queued tasks). They can't propagate into C, so they
    * go here. Default: print the stack trace. Set from the GUI thread.
    */
  var onError: Throwable => Unit = _.printStackTrace()
  /** Number of errors reported so far (the example runner checks it). */
  @volatile var errorCount: Int = 0
  private[fltk] def reportError(t: Throwable): Unit =
    errorCount += 1
    try onError(t)
    catch case NonFatal(e) => e.printStackTrace()

  // ------------------------------------------------------------ timers ------

  /** Runs `f` on the GUI thread after `seconds`. The [[Timeout]] handle can
    * cancel it or, from inside `f`, re-arm it with `repeat` (drift-free).
    */
  def addTimeout(seconds: Double)(f: Timeout => Unit): Timeout =
    checkThread()
    val t = Timeout(f)
    t.arm(seconds, repeat = false)
    t

  /** Diagnostics: timeouts that are armed (not yet run, not cancelled). */
  def pendingTimeouts: Int = Timeout.armedCount

  /** Runs `f` every `seconds` until the returned handle is cancelled. */
  def repeat(seconds: Double)(f: Timeout => Unit): Timeout =
    addTimeout(seconds) { t => t.repeat(seconds); f(t) }

  // ---------------------------------------------------------- awake -------

  /** Thread-safe: wakes the event loop (`Fl::awake()`). */
  def awake(): Unit = if guiThread != null then fl.Fl_awake()

  // ------------------------------------------------------- misc globals ----

  /** FLTK's version, e.g. 1.0405 for 1.4.5. */
  def version: Double = fl.Fl_version()
  def apiVersion: Int = fl.Fl_api_version()
  def abiVersion: Int = fl.Fl_abi_version()

  /** Processes pending events (or waits up to `seconds` for one). False
    * only if FLTK reports an error, not when no window is left (check
    * `Windows.first` for that). GUI thread only; prefer [[run]].
    */
  def waitFor(seconds: Double): Boolean = { checkThread(); fl.Fl_wait_for(seconds) >= 0 }
  /** Redraws all windows. */
  def redraw(): Unit = { checkThread(); fl.Fl_redraw() }
  /** Draws pending updates now. */
  def flush(): Unit = { checkThread(); fl.Fl_flush() }

  def scheme: Scheme =
    checkThread()
    val n = fl.Fl_scheme_string()
    val s = if n == null then "" else fromCString(n)
    Scheme.values.find(_.name == s).getOrElse(Scheme.Base)
  // ------------------------------------------------------- misc globals ----

  def scheme_=(scheme: Scheme): Unit = setScheme(scheme)
  def setScheme(scheme: Scheme): Unit =
    checkThread()
    val _ = Zone(fl.Fl_set_scheme(toCString(scheme.name)))

  /** Default background (and so look) of widgets. */
  def setBackground(r: Int, g: Int, b: Int): Unit  = { checkThread(); fl.Fl_background(r.toUByte, g.toUByte, b.toUByte) }
  /** Background of text fields and lists. */
  def setBackground2(r: Int, g: Int, b: Int): Unit = { checkThread(); fl.Fl_background2(r.toUByte, g.toUByte, b.toUByte) }
  /** Default text/label color. */
  def setForeground(r: Int, g: Int, b: Int): Unit  = { checkThread(); fl.Fl_foreground(r.toUByte, g.toUByte, b.toUByte) }
  /** Whether keyboard focus is shown (dotted box). */
  def visibleFocus_=(on: Boolean): Unit = { checkThread(); fl.Fl_set_visible_focus(if on then 1 else 0) }
  def visibleFocus: Boolean = { checkThread(); fl.Fl_visible_focus() != 0 }
  /** Lets ctrl/cmd +/- zoom the whole UI. */
  def keyboardScreenScaling(on: Boolean): Unit = { checkThread(); fl.Fl_keyboard_screen_scaling(if on then 1 else 0) }
  /** Why the current callback runs (FLTK 1.4's `Fl::callback_reason()`). */
  def callbackReason: CallbackReason = { checkThread(); CallbackReason(fl.Fl_callback_reason()) }

  // ------------------------------------------------------- event state ----
  // FLTK keeps the current event in globals, valid while it's being handled
  // (in a handle hook or a callback).

  def event: Event          = { checkThread(); Event(fl.Fl_event()) }
  def eventX: Int           = { checkThread(); fl.Fl_event_x() }
  def eventY: Int           = { checkThread(); fl.Fl_event_y() }
  def eventCoords: (Int, Int) = (eventX, eventY)
  def eventXRoot: Int       = { checkThread(); fl.Fl_event_x_root() }
  def eventYRoot: Int       = { checkThread(); fl.Fl_event_y_root() }
  def eventDx: Int          = { checkThread(); fl.Fl_event_dx() }
  def eventDy: Int          = { checkThread(); fl.Fl_event_dy() }
  /** Mouse button of the last push/release: 1 left, 2 middle, 3 right. */
  def eventButton: Int      = { checkThread(); fl.Fl_event_button() }
  /** Clicks after the first, for double clicks (1 = double). */
  def eventClicks: Int      = { checkThread(); fl.Fl_event_clicks() }
  def eventIsClick: Boolean = { checkThread(); fl.Fl_event_is_click() != 0 }
  def eventKey: Key         = { checkThread(); Key(fl.Fl_event_key()) }
  def eventOriginalKey: Key = { checkThread(); Key(fl.Fl_event_original_key()) }
  def eventKeyDown(k: Key): Boolean = { checkThread(); fl.Fl_event_key_down(k.code) != 0 }
  /** Text typed by a key event, or pasted/dropped text. */
  def eventText: String     = { checkThread(); val t = fl.Fl_event_text(); if t == null then "" else fromCString(t) }
  def eventLength: Int      = { checkThread(); fl.Fl_event_length() }
  /** Modifier keys and mouse buttons held. */
  def eventState: Shortcut  = { checkThread(); Shortcut(fl.Fl_event_state()) }
  def eventShift: Boolean   = { checkThread(); fl.Fl_event_shift() != 0 }
  def eventCtrl: Boolean    = { checkThread(); fl.Fl_event_ctrl() != 0 }
  def eventAlt: Boolean     = { checkThread(); fl.Fl_event_alt() != 0 }
  /** Cmd on macOS, Ctrl elsewhere. */
  def eventCommand: Boolean = { checkThread(); fl.Fl_event_command() != 0 }
  def eventInside(x: Int, y: Int, w: Int, h: Int): Boolean = { checkThread(); fl.Fl_event_inside(x, y, w, h) != 0 }
  /** The widget under the mouse, the one being pushed, the focused one. */
  def belowMouse: Option[Widget] = { checkThread(); Widget.fromRaw(fl.Fl_belowmouse()) }
  def pushed: Option[Widget]     = { checkThread(); Widget.fromRaw(fl.Fl_pushed()) }
  def focus: Option[Widget]      = { checkThread(); Widget.fromRaw(fl.Fl_focus()) }
  def focus_=(w: Widget): Unit = setFocus(w)
  def setFocus(w: Widget): Unit  = { checkThread(); fl.Fl_set_focus(w.raw.asInstanceOf[Ptr[Byte]]) }

  /** Copies FLTK's current event state. Meaningful inside a handler/callback. */
  def eventInfo(): EventInfo =
    EventInfo(event, eventX, eventY, eventButton, eventClicks, eventKey, eventText, eventDx, eventDy, eventState)

/** A timer from [[App.addTimeout]]. GUI thread only. */
final class Timeout private[fltk] (f: Timeout => Unit):
  private[fltk] val id = Timeout.newId()
  private var pending  = false

  /** True until it ran (without re-arming) or was cancelled. */
  def active: Boolean = pending
  /** From inside its own callback: runs again `seconds` after the time it
    * was due (FLTK's `repeat_timeout`, so periodic timers don't drift).
    */
  def repeat(seconds: Double): Unit = arm(seconds, repeat = true)
  /** Runs it again `seconds` from now. */
  def restart(seconds: Double): Unit = { cancel(); arm(seconds, repeat = false) }
  def cancel(): Unit =
    App.checkThread()
    if pending then
      fl.Fl_remove_timeout(Timeout.trampoline, Timeout.data(id))
      pending = false
      Timeout.live.remove(id)

  private[fltk] def arm(seconds: Double, repeat: Boolean): Unit =
    App.checkThread()
    if repeat then fl.Fl_repeat_timeout(seconds, Timeout.trampoline, Timeout.data(id))
    else fl.Fl_add_timeout(seconds, Timeout.trampoline, Timeout.data(id))
    pending = true
    Timeout.live(id) = this // only armed timers are reachable; ids are never reused

  private[fltk] def fire(): Unit =
    pending = false
    f(this) // may call repeat()

private[fltk] object Timeout:
  // The C side only holds a number; the live timers are reachable from here.
  private[fltk] val live = scala.collection.mutable.LongMap.empty[Timeout]
  private var nextId     = 1L
  def newId(): Long      = { val i = nextId; nextId += 1; i }
  /** Armed timers (for leak checks). */
  def armedCount: Int    = live.size
  def data(id: Long): Ptr[Byte] = fromRawPtr[Byte](Intrinsics.castLongToRawPtr(id))
  val trampoline: CFuncPtr1[Ptr[Byte], Unit] = CFuncPtr1.fromScalaFunction { (d: Ptr[Byte]) =>
    Callbacks.guard(()) {
      val t = Timeout.live.get(d.toLong)
      t.foreach { tm =>
        tm.fire()
        if !tm.active then Timeout.live.remove(tm.id)
      }
    }
  }

/** A snapshot of FLTK's current event (see [[App.eventInfo]]). */
final case class EventInfo(
    event: Event,
    x: Int,
    y: Int,
    button: Int,
    clicks: Int,
    key: Key,
    text: String,
    dx: Int,
    dy: Int,
    state: Shortcut
)

enum Scheme(private[fltk] val name: String):
  case Base    extends Scheme("base")
  case Gtk     extends Scheme("gtk+")
  case Gleam   extends Scheme("gleam")
  case Plastic extends Scheme("plastic")
  case Oxy     extends Scheme("oxy")

/** Monitors. */
object Screen extends ScreenExtras:
  def count: Int = { App.checkThread(); fl.Fl_screen_count() }
  /** The screen containing (x, y). */
  def num(x: Int, y: Int): Int = { App.checkThread(); fl.Fl_screen_num(x, y) }
  /** (x, y, w, h) of screen `n`. */
  def bounds(n: Int): (Int, Int, Int, Int) = xywh((a, b, c, d) => fl.Fl_screen_xywh(a, b, c, d, n))
  /** Usable area of screen `n` (without menu bars, docks, task bars). */
  def workArea(n: Int): (Int, Int, Int, Int) = xywh((a, b, c, d) => fl.Fl_screen_work_area(a, b, c, d, n))
  /** (horizontal, vertical) DPI of screen `n`. */
  def dpi(n: Int): (Float, Float) =
    App.checkThread()
    Zone { val a = alloc[CFloat](2); fl.Fl_screen_dpi(a, a + 1, n); (a(0), a(1)) }
  /** FLTK's UI scale factor on screen `n`. */
  def scale(n: Int): Float = { App.checkThread(); fl.Fl_screen_scale(n) }
  def scalingSupported: Boolean = { App.checkThread(); fl.Fl_screen_scaling_supported() != 0 }
  private def xywh(f: (Ptr[CInt], Ptr[CInt], Ptr[CInt], Ptr[CInt]) => Unit) =
    App.checkThread()
    Zone { val a = alloc[CInt](4); f(a, a + 1, a + 2, a + 3); (a(0), a(1), a(2), a(3)) }

/** The Objective-C runtime's autorelease pools (macOS only: every call is
  * guarded by `LinktimeInfo.isMac`, so other platforms don't link it).
  */
@extern
private[fltk] object ObjC:
  def objc_autoreleasePoolPush(): Ptr[Byte] = extern
  def objc_autoreleasePoolPop(pool: Ptr[Byte]): Unit = extern
