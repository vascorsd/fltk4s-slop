package fltk

import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import scala.concurrent.ExecutionContext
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
object App:
  @volatile private var guiThread: Thread | Null = null
  @volatile private var quitRequested            = false

  private val tasks       = ConcurrentLinkedQueue[Runnable]()
  private val wakePending = AtomicBoolean(false)

  /** Initialises FLTK. The calling thread becomes the GUI thread. Called
    * automatically by the first widget or `run`; idempotent.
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

  private[fltk] def checkThread(): Unit =
    val t = guiThread
    if t == null then init()
    else if t ne Thread.currentThread() then
      throw NotOnGuiThreadException(
        s"FLTK used from thread '${Thread.currentThread().getName}', but the GUI thread is " +
          s"'${t.getName}'. Use App.execute (or the fltk-effect layer) from other threads."
      )

  // ---------------------------------------------------------- event loop ----

  /** Runs the event loop until the last window is closed or [[quit]] is
    * called. Like FLTK's `Fl::run()`.
    */
  def run(): Unit = loop(untilNoWindows = true)

  /** Runs the event loop until [[quit]] is called, even with no windows. */
  def runUntilQuit(): Unit = loop(untilNoWindows = false)

  /** Thread-safe. Makes `run`/`runUntilQuit` return. */
  def quit(): Unit =
    quitRequested = true
    if guiThread != null then fl.Fl_awake()

  /** Processes pending events without blocking. GUI thread only. */
  def check(): Unit =
    checkThread()
    val _ = fl.Fl_check()

  private final val Forever = 1e20 // FLTK's own FOREVER

  private def loop(untilNoWindows: Boolean): Unit =
    checkThread()
    def keepGoing = !quitRequested && !(untilNoWindows && fl.Fl_first_window() == null)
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
    def reportFailure(t: Throwable): Unit  = t.printStackTrace()

  private var loopDraining = false // GUI thread only

  private def loopDrain(): Unit =
    loopDraining = true
    try drain()
    finally loopDraining = false

  // Only drain when a nested loop is running: started by a task we're running
  // (loopDraining) or by a widget callback (depth > 0). The checks run at the
  // start of our own top-level wait are skipped: our loop drains right after.
  private val drainCheck: CFuncPtr1[Ptr[Byte], Unit] = CFuncPtr1.fromScalaFunction { (_: Ptr[Byte]) =>
    if App.loopDraining || Callbacks.depth > 0 then App.drain()
  }

  private def drain(): Unit =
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
        try task.run()
        catch case NonFatal(t) => t.printStackTrace()

  // ------------------------------------------------------- misc globals ----

  def setScheme(scheme: Scheme): Unit =
    checkThread()
    val _ = Zone(fl.Fl_set_scheme(toCString(scheme.name)))

  def setBackground(r: Int, g: Int, b: Int): Unit =
    checkThread()
    fl.Fl_background(r.toUByte, g.toUByte, b.toUByte)

  /** Copies FLTK's current event state. Meaningful inside a handler/callback. */
  def eventInfo(): EventInfo =
    checkThread()
    val text = fl.Fl_event_text()
    EventInfo(
      event = Event.fromC(fl.Fl_event()),
      x = fl.Fl_event_x(),
      y = fl.Fl_event_y(),
      button = fl.Fl_event_button(),
      clicks = fl.Fl_event_clicks(),
      key = fl.Fl_event_key(),
      text = if text == null then "" else fromCString(text),
      dx = fl.Fl_event_dx(),
      dy = fl.Fl_event_dy()
    )
