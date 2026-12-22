package fltk

import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import scala.collection.mutable
import scala.reflect.ClassTag
import scala.scalanative.libc.string
import scala.scalanative.runtime.{fromRawPtr, Intrinsics}
import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.sys.fl

// The parts of Rust's `fltk::app` beyond the event loop (App.scala): channels,
// idle/check callbacks, global looks, fonts, clipboard, event extras, widget
// ids. Mixed into `object App`, so they are `App.xxx` members.

// ------------------------------------------------------------- channels ----

/** A message queue from any thread to the GUI thread (Rust's `app::channel`).
  *
  * `send` is thread-safe and wakes the event loop; the GUI thread takes
  * messages with `recv` (non-blocking), typically in a hand-written loop:
  * {{{
  * val (s, r) = App.channel[Msg]()
  * button.emit(s, Msg.Clicked)                // or s.send(...) from any thread
  * while App.waitEvent() do
  *   r.recv().foreach { case Msg.Clicked => ... }
  * }}}
  *
  * Unlike Rust's (one global queue shared by all channels), each channel has
  * its own unbounded queue: no message is lost or mixed up, whatever the
  * number of senders. FLTK's own message mechanisms aren't used (its awake
  * ring holds 1023 entries, `Fl::thread_msg` one value); FLTK only gets a
  * wake-up, coalesced while one is pending.
  *
  * Threads: never call `fltk.sys.fl.Fl_lock()` on the GUI thread yourself
  * (App.init already took FLTK's lock once; it's recursive but `Fl::wait`
  * releases it only once, so other threads waiting for it would starve).
  * Other threads don't need FLTK's lock to `send`.
  */
final class Channel[T]:
  private val queue       = ConcurrentLinkedQueue[AnyRef]()
  private val wakePending = AtomicBoolean(false)

  val sender: Channel.Sender[T]     = Channel.Sender(this)
  val receiver: Channel.Receiver[T] = Channel.Receiver(this)

  /** Thread-safe. Queues `msg` (not null) and wakes the event loop. */
  def send(msg: T): Unit =
    val m = msg.asInstanceOf[AnyRef]
    if m eq null then throw NullPointerException("Channel.send(null)")
    queue.add(m)
    if wakePending.compareAndSet(false, true) then App.awake()

  /** Thread-safe. The oldest message, if any (doesn't wait). */
  def recv(): Option[T] =
    // Cleared before polling: a message queued after this sees the flag
    // clear and wakes the loop itself; one queued before is either taken
    // now or seen by the isEmpty check below, which wakes the loop again so
    // that `while App.waitEvent() do r.recv()` loops get every message.
    wakePending.set(false)
    val m = queue.poll()
    if m eq null then None
    else
      if !queue.isEmpty then App.awake()
      Some(m.asInstanceOf[T])

  /** Thread-safe. All queued messages, oldest first. */
  def recvAll(): List[T] =
    val b = List.newBuilder[T]
    var m = recv()
    while m.isDefined do { b += m.get; m = recv() }
    b.result()

  /** Thread-safe. Number of queued messages. */
  def pending: Int = queue.size

object Channel:
  /** The sending end: thread-safe, can be shared freely. */
  final class Sender[T] private[Channel] (ch: Channel[T]):
    /** Thread-safe. See [[Channel.send]]. */
    def send(msg: T): Unit = ch.send(msg)
  /** The receiving end. */
  final class Receiver[T] private[Channel] (ch: Channel[T]):
    /** Thread-safe. See [[Channel.recv]]. */
    def recv(): Option[T] = ch.recv()
    def recvAll(): List[T] = ch.recvAll()
    def pending: Int = ch.pending

/** FLTK's contrast algorithms (`FL_CONTRAST_*`, FL/Enumerations.H). */
opaque type ContrastMode = Int
object ContrastMode:
  inline def apply(code: Int): ContrastMode = code
  /** Always the foreground color. */
  val None: ContrastMode = 0
  /** FLTK 1.3's function. */
  val Legacy: ContrastMode = 1
  /** Perceived lightness (CIELAB L*): FLTK 1.4's default. */
  val Cielab: ContrastMode = 2
  /** The function given to `App.setContrastFunction`. */
  val Custom: ContrastMode = 3
  extension (m: ContrastMode) inline def code: Int = m

/** Global data reachable from anywhere by its type (Rust's
  * `app::GlobalState`). Thread-safe (calls are serialised).
  */
final class GlobalState[T] private (private var value: T):
  /** Runs `f` on the value (it may mutate it) and returns its result. */
  def withValue[V](f: T => V): V = synchronized(f(value))
  def get: T = synchronized(value)
  def set(v: T): Unit = synchronized { value = v }

object GlobalState:
  private val states = mutable.HashMap.empty[Class[?], GlobalState[?]]
  /** Creates (or replaces) the global state of type T. */
  def apply[T](initial: T)(using ct: ClassTag[T]): GlobalState[T] =
    val s = new GlobalState(initial)
    states.synchronized(states(ct.runtimeClass) = s)
    s
  /** The global state of type T; throws if none was created. */
  def get[T](using ct: ClassTag[T]): GlobalState[T] =
    states.synchronized(states.get(ct.runtimeClass))
      .getOrElse(throw java.util.NoSuchElementException(s"no GlobalState for ${ct.runtimeClass.getName}"))
      .asInstanceOf[GlobalState[T]]

extension [W <: Widget](w: W)
  /** Makes the widget's callback send `msg` (Rust's `emit`). */
  def emit[T](s: Channel.Sender[T], msg: T): Unit = w.setCallback(_ => s.send(msg))
  /** Gives the widget an id for [[AppExtras.widgetFromId]] (Rust's `with_id`). */
  def withId(id: String): W = { App.setWidgetId(w, id); w }

// ----------------------------------------------------------- idle/check ----

/** An idle or check callback from [[AppExtras.addIdle]] / [[AppExtras.addCheck]]. GUI thread only. */
final class IdleHandle private[fltk] (private[fltk] val id: Long, kind: IdleHandle.Kind, f: IdleHandle => Unit):
  private var on = true
  def active: Boolean = on
  /** Stops it (also fine from inside its own callback). */
  def remove(): Unit =
    App.checkThread()
    if on then
      on = false
      kind.remove(IdleHandle.data(id))
      IdleHandle.live.remove(id)
  private[fltk] def fire(): Unit = if on then f(this)

private[fltk] object IdleHandle:
  final class Kind(val add: Ptr[Byte] => Unit, val remove: Ptr[Byte] => Unit)
  val live = mutable.LongMap.empty[IdleHandle]
  private var nextId = 1L
  def newId(): Long = { val i = nextId; nextId += 1; i }
  def data(id: Long): Ptr[Byte] = fromRawPtr[Byte](Intrinsics.castLongToRawPtr(id))
  val trampoline: CFuncPtr1[Ptr[Byte], Unit] = CFuncPtr1.fromScalaFunction { (d: Ptr[Byte]) =>
    Callbacks.guard(())(IdleHandle.live.get(d.toLong).foreach(_.fire()))
  }
  val Idle  = Kind(d => fl.Fl_add_idle(trampoline, d), d => fl.Fl_remove_idle(trampoline, d))
  val Check = Kind(d => fl.Fl_add_check(trampoline, d), d => fl.Fl_remove_check(trampoline, d))

/** Information about one screen (Rust's `app::Screen`). */
final case class ScreenInfo(n: Int, x: Int, y: Int, w: Int, h: Int):
  def workArea: (Int, Int, Int, Int) = Screen.workArea(n)
  def dpi: (Float, Float)             = Screen.dpi(n)
  def scale: Float                    = Screen.scale(n)
  def scale_=(f: Float): Unit = setScale(f)
  def setScale(f: Float): Unit        = Screen.setScale(n, f)

/** Mixed into `object Screen`. */
trait ScreenExtras:
  private def xywh(f: (Ptr[CInt], Ptr[CInt], Ptr[CInt], Ptr[CInt]) => Unit) =
    App.checkThread()
    Zone { val a = alloc[CInt](4); f(a, a + 1, a + 2, a + 3); (a(0), a(1), a(2), a(3)) }
  /** All screens. */
  def all: IndexedSeq[ScreenInfo] =
    App.checkThread()
    (0 until fl.Fl_screen_count()).map { n =>
      val (x, y, w, h) = xywh((a, b, c, d) => fl.Fl_screen_xywh(a, b, c, d, n))
      ScreenInfo(n, x, y, w, h)
    }
  /** The screen containing most of the rectangle. */
  def numInside(x: Int, y: Int, w: Int, h: Int): Int = { App.checkThread(); fl.Fl_screen_num_inside(x, y, w, h) }
  def xywhAt(x: Int, y: Int): (Int, Int, Int, Int) = xywh((a, b, c, d) => fl.Fl_screen_xywh_at(a, b, c, d, x, y))
  def xywhInside(x: Int, y: Int, w: Int, h: Int): (Int, Int, Int, Int) =
    xywh((a, b, c, d) => fl.Fl_screen_xywh_inside(a, b, c, d, x, y, w, h))
  def xywhMouse: (Int, Int, Int, Int) = xywh((a, b, c, d) => fl.Fl_screen_xywh_mouse(a, b, c, d))
  def workAreaAt(x: Int, y: Int): (Int, Int, Int, Int) = xywh((a, b, c, d) => fl.Fl_screen_work_area_at(a, b, c, d, x, y))
  def workAreaMouse: (Int, Int, Int, Int) = xywh((a, b, c, d) => fl.Fl_screen_work_area_mouse(a, b, c, d))
  /** Sets FLTK's UI scale factor of screen `n`. */
  def setScale(n: Int, f: Float): Unit = { App.checkThread(); fl.Fl_set_screen_scale(n, f) }
  /** Size of the main screen's work area (Rust's `screen_size`). */
  def size: (Int, Int) = { App.checkThread(); (fl.Fl_w(), fl.Fl_h()) }
  /** Origin of the main screen's work area (Rust's `screen_coords`). */
  def coords: (Int, Int) = { App.checkThread(); (fl.Fl_screen_x(), fl.Fl_screen_y()) }

// -------------------------------------------------------- object App part ----

/** Mixed into `object App`: everything here is `App.xxx`. GUI thread only,
  * except where documented as thread-safe.
  */
trait AppExtras:
  // --- channels & threads ---
  type Channel[T]  = fltk.Channel[T]
  type Sender[T]   = fltk.Channel.Sender[T]
  type Receiver[T] = fltk.Channel.Receiver[T]
  /** Thread-safe. A new channel, as (sender, receiver) (Rust's `app::channel`). */
  def channel[T](): (Sender[T], Receiver[T]) = { val c = fltk.Channel[T](); (c.sender, c.receiver) }

  /** Thread-safe. Runs `f` on the GUI thread soon (Rust's `awake_callback`).
    * Same as [[App.execute]]: our own queue, so bursts of any size are fine
    * (FLTK's `Fl::awake(cb, data)` ring drops entries past 1023).
    */
  def awakeCallback(f: => Unit): Unit = App.execute(() => f)

  /** Thread-safe. Blocks the calling thread for `seconds` (Rust's `app::sleep`). */
  def sleep(seconds: Double): Unit = Thread.sleep((seconds * 1000).toLong)

  /** True if events are pending, i.e. [[App.check]] would do something.
    * Handles nothing itself (FLTK's `Fl::ready`).
    */
  def ready(): Boolean = { App.checkThread(); fl.Fl_ready() != 0 }
  /** One of FLTK's global options (`Fl::option`). Defaults come from FLTK's
    * preferences, so they may differ between machines.
    */
  def option(o: AppOption): Boolean = { App.checkThread(); fl.Fl_option(o.ordinal) != 0 }
  /** Sets one of FLTK's global options for this program (`Fl::option(o, b)`). */
  def setOption(o: AppOption, on: Boolean): Unit = { App.checkThread(); fl.Fl_set_option(o.ordinal, if on then 1 else 0) }
  /** Whether the OS asked the program to quit (macOS Cmd-Q, once every window
    * accepted closing). The flag stays set, and `run`, `runUntilQuit` and
    * `waitEvent` return at once while it is: clear it with
    * `programShouldQuit(false)` to keep going.
    */
  def shouldProgramQuit: Boolean = { App.checkThread(); fl.Fl_should_program_quit() != 0 }
  def programShouldQuit(on: Boolean): Unit = { App.checkThread(); fl.Fl_program_should_quit(if on then 1 else 0) }

  // --- idle & check ---
  /** Runs `f` over and over while the event loop is idle. The loop then never
    * sleeps: remove it when done (`h.remove()`, also from inside `f`).
    */
  def addIdle(f: IdleHandle => Unit): IdleHandle = addHook(IdleHandle.Idle, f)
  /** Runs `f` every time the event loop is about to wait (after handling events). */
  def addCheck(f: IdleHandle => Unit): IdleHandle = addHook(IdleHandle.Check, f)
  def removeIdle(h: IdleHandle): Unit  = h.remove()
  def removeCheck(h: IdleHandle): Unit = h.remove()
  def hasIdle(h: IdleHandle): Boolean  = { App.checkThread(); h.active }
  def hasCheck(h: IdleHandle): Boolean = { App.checkThread(); h.active }
  private def addHook(kind: IdleHandle.Kind, f: IdleHandle => Unit): IdleHandle =
    App.checkThread()
    val h = new IdleHandle(IdleHandle.newId(), kind, f)
    IdleHandle.live(h.id) = h
    kind.add(IdleHandle.data(h.id))
    h

  // --- global event handlers ---
  private var handlers: Vector[Event => Boolean] = Vector.empty
  private var handlerInstalled                   = false
  /** Sees events no widget used (and shortcuts, custom events sent to no
    * window). Return true if you used it. cfltk has no `Fl_remove_handler`,
    * so one C handler stays installed for good; [[removeHandler]] removes
    * yours from it.
    */
  def addHandler(f: Event => Boolean): Unit =
    App.checkThread()
    handlers :+= f
    if !handlerInstalled then
      handlerInstalled = true
      fl.Fl_add_handler(AppExtras.globalHandler)
  def removeHandler(f: Event => Boolean): Unit = { App.checkThread(); handlers = handlers.filterNot(_ eq f) }
  private[fltk] def fireHandlers(e: Event): Boolean = handlers.exists(h => h(e))

  /** Sends event `e` to window `w` as if it came from the OS (custom events:
    * numbers above 30). True if some widget used it.
    */
  def handle(e: Event, w: WindowExt): Boolean = { App.checkThread(); fl.Fl_handle(e.code, w.raw.asInstanceOf[Ptr[Byte]]) != 0 }
  /** [[handle]] to the first window; false if there's none (Rust's `handle_main`). */
  def handleMain(e: Event): Boolean = Windows.first.exists(handle(e, _))

  // --- the event dispatcher (Fl::event_dispatch) ---
  private var dispatcher: Option[(Event, Option[WindowExt]) => Boolean] = None
  /** Puts `f` between the system and the widgets (`Fl::event_dispatch`):
    * FLTK calls `f(event, window)` for every event instead of delivering it,
    * and `f` delivers it with [[deliver]] or drops it by not doing so. It
    * returns what `deliver` returned (whether a widget used the event), or
    * false. The event data (`eventKey`, `eventText`, ...) can be read in `f`.
    * If `f` throws, the error goes to [[onError]] and the event is delivered.
    * Replaces any earlier dispatcher; [[resetEventDispatch]] restores FLTK's.
    */
  def setEventDispatch(f: (Event, Option[WindowExt]) => Boolean): Unit =
    App.checkThread()
    dispatcher = Some(f)
    fl.Fl_event_dispatch(AppExtras.dispatchTrampoline)
  /** FLTK delivers events itself again. */
  def resetEventDispatch(): Unit =
    App.checkThread()
    dispatcher = None
    fl.Fl_event_dispatch(null)
  /** Delivers `e` to the widgets of `w` the way FLTK does when there is no
    * dispatcher (`Fl::handle_`): call it from a [[setEventDispatch]]
    * function. True if a widget used it.
    */
  def deliver(e: Event, w: Option[WindowExt]): Boolean =
    App.checkThread()
    fl.Fl_handle_(e.code, w.fold(null)(_.raw.asInstanceOf[Ptr[Byte]])) != 0
  private[fltk] def dispatch(e: Int, w: Ptr[Byte]): Int =
    val event  = Event(e)
    val window = if w == null then None else Widget.fromRawWindow(w)
    dispatcher match
      case None    => fl.Fl_handle_(e, w)
      case Some(f) =>
        try if f(event, window) then 1 else 0
        catch case scala.util.control.NonFatal(t) => { App.reportError(t); fl.Fl_handle_(e, w) }

  // --- event extras (Rust's app::event_*) ---
  def eventInsideWidget(w: Widget): Boolean = App.eventInside(w.x, w.y, w.w, w.h)
  /** Makes FLTK treat `w` as the widget under the mouse (`Fl::belowmouse`). */
  def setBelowMouse(w: Widget): Unit = { App.checkThread(); fl.Fl_set_belowmouse(w.widgetPtr) }
  /** No widget is under the mouse afterwards, as far as FLTK knows. */
  def clearBelowMouse(): Unit = { App.checkThread(); fl.Fl_set_belowmouse(null) }
  /** The mouse position on the screen, right now. */
  def getMouse: (Int, Int) = { App.checkThread(); Zone { val a = alloc[CInt](2); fl.Fl_get_mouse(a, a + 1); (a(0), a(1)) } }
  /** In a key handler: Some(number of chars to delete before inserting the
    * event text) if the key is text input (Fl::compose), else None.
    */
  def compose(): Option[Int] = { App.checkThread(); Zone { val d = alloc[CInt](1); if fl.Fl_compose(d) != 0 then Some(d(0)) else None } }
  def composeReset(): Unit = { App.checkThread(); fl.Fl_compose_reset() }
  /** Starts a drag-and-drop of the selection (from a push/drag handler). */
  def dnd(): Unit = { App.checkThread(); val _ = fl.Fl_dnd() }

  // --- clipboard ---
  /** Puts `text` on the system clipboard. */
  def copy(text: String): Unit = copyTo(text, 1)
  /** Puts `text` in the selection buffer (X11 primary selection; elsewhere an internal buffer). */
  def copy2(text: String): Unit = copyTo(text, 0)
  private def copyTo(text: String, dest: Int): Unit =
    App.checkThread()
    Zone { val c = toCString(text); fl.Fl_copy(c, string.strlen(c).toInt, dest) }
  /** Pastes the clipboard's text into `w`: `w` gets an `Event.Paste` with
    * the text in [[eventText]] (inputs insert it themselves). May be async.
    */
  def paste(w: Widget): Unit = { App.checkThread(); fl.Fl_paste_text(w.widgetPtr, 1) }
  /** [[paste]] from the selection buffer. */
  def paste2(w: Widget): Unit = { App.checkThread(); fl.Fl_paste_text(w.widgetPtr, 0) }
  def pasteImage(w: Widget): Unit = { App.checkThread(); fl.Fl_paste_image(w.widgetPtr, 1) }
  /** Whether the clipboard has text (`image = false`) or an image. */
  def clipboardContains(image: Boolean = false): Boolean =
    App.checkThread(); Zone(fl.Fl_clipboard_contains(toCString(if image then "image" else "text/plain")) != 0)

  // --- windows ---
  /** All shown windows, subwindows included (FLTK's list of shown windows,
    * `Fl::first_window`/`next_window`, has them; its comments say top-level).
    */
  def windows: List[WindowExt] = Windows.all
  def firstWindow: Option[WindowExt] = Windows.first
  def nextWindow(w: WindowExt): Option[WindowExt] =
    App.checkThread(); Widget.fromRawWindow(fl.Fl_next_window(w.raw.asInstanceOf[Ptr[Byte]]))
  /** The top modal window, if any. */
  def modal: Option[WindowExt] = { App.checkThread(); Widget.fromRawWindow(fl.Fl_modal()) }

  // --- screens (also see `Screen`) ---
  def screenCount: Int = Screen.count
  def screenNum(x: Int, y: Int): Int = Screen.num(x, y)
  /** (x, y, w, h) of screen `n`. */
  def screenXywh(n: Int): (Int, Int, Int, Int) = Screen.bounds(n)
  def screenWorkArea(n: Int): (Int, Int, Int, Int) = Screen.workArea(n)
  def screenDpi(n: Int): (Float, Float) = Screen.dpi(n)
  def screenScale(n: Int): Float = Screen.scale(n)
  def setScreenScale(n: Int, f: Float): Unit = Screen.setScale(n, f)
  def screenSize: (Int, Int) = Screen.size
  def screenCoords: (Int, Int) = Screen.coords

  // --- looks (Rust's names) ---
  def background(r: Int, g: Int, b: Int): Unit  = App.setBackground(r, g, b)
  def background2(r: Int, g: Int, b: Int): Unit = App.setBackground2(r, g, b)
  def foreground(r: Int, g: Int, b: Int): Unit  = App.setForeground(r, g, b)
  def setBackgroundColor(r: Int, g: Int, b: Int): Unit  = App.setBackground(r, g, b)
  def setBackground2Color(r: Int, g: Int, b: Int): Unit = App.setBackground2(r, g, b)
  def setForegroundColor(r: Int, g: Int, b: Int): Unit  = App.setForeground(r, g, b)
  /** Default selection color. */
  def setSelectionColor(r: Int, g: Int, b: Int): Unit =
    App.checkThread(); fl.Fl_selection_color(r.toUByte, g.toUByte, b.toUByte)
  /** Color of inactive widgets. */
  def setInactiveColor(r: Int, g: Int, b: Int): Unit =
    App.checkThread(); fl.Fl_inactive_color(r.toUByte, g.toUByte, b.toUByte)
  /** Changes colormap entry `c`. */
  def setColor(c: Color, r: Int, g: Int, b: Int): Unit = { App.checkThread(); fl.Fl_set_color(c.code.toUInt, r.toUByte, g.toUByte, b.toUByte) }
  def setColorWithAlpha(c: Color, r: Int, g: Int, b: Int, a: Int): Unit =
    App.checkThread(); fl.Fl_set_color_with_alpha(c.code.toUInt, r.toUByte, g.toUByte, b.toUByte, a.toUByte)
  /** Takes the colors from the system (X resources, Windows/macOS settings). */
  def getSystemColors(): Unit = { App.checkThread(); fl.Fl_get_system_colors() }
  def reloadScheme(): Boolean = { App.checkThread(); fl.Fl_reload_scheme() != 0 }
  def setVisibleFocus(on: Boolean): Unit = App.visibleFocus = on
  /** Default width of scrollbars. */
  def scrollbarSize: Int = { App.checkThread(); fl.Fl_scrollbar_size() }
  def scrollbarSize_=(px: Int): Unit = setScrollbarSize(px)
  def setScrollbarSize(px: Int): Unit = { App.checkThread(); fl.Fl_set_scrollbar_size(px) }
  def menuLinespacing: Int = { App.checkThread(); fl.Fl_menu_linespacing() }
  def menuLinespacing_=(px: Int): Unit = setMenuLinespacing(px)
  def setMenuLinespacing(px: Int): Unit = { App.checkThread(); fl.Fl_set_menu_linespacing(px) }
  /** Makes box type `old` draw like `newType` everywhere (Rust's `set_frame_type2`). */
  def setFrameType2(old: BoxType, newType: BoxType): Unit = { App.checkThread(); fl.Fl_set_box_type(old.code, newType.code) }
  /** Makes box type `box` draw with `draw(x, y, w, h, color)` everywhere
    * (`Fl::set_boxtype`, Rust's `set_frame_type_cb`). Its border, what
    * `box.dx`..`box.dh` report, is FLTK's: the inside starts `dx`, `dy` in
    * and is `dw`, `dh` smaller (both sides), each 0 to 255. Use
    * [[BoxType.FreeBoxType]] and the codes after it for new box types;
    * standard ones can be redrawn too.
    *
    * FLTK keeps a plain C function per box type and passes it no data and
    * not the box type, so each box type set here takes one of 32 fixed
    * functions; setting the same box type again reuses its own. An
    * exception in `draw` goes to [[onError]].
    */
  def setFrameTypeCb(box: BoxType, dx: Int, dy: Int, dw: Int, dh: Int)(draw: (Int, Int, Int, Int, Color) => Unit): Unit =
    App.checkThread()
    require(Seq(dx, dy, dw, dh).forall(v => v >= 0 && v <= 255), s"box border ($dx, $dy, $dw, $dh): each in 0..255")
    val slot = AppExtras.boxSlotOf.getOrElse(box.code, {
      val n = AppExtras.boxSlotOf.size
      if n >= AppExtras.BoxSlots then
        throw IllegalStateException(s"setFrameTypeCb: all ${AppExtras.BoxSlots} custom box types are in use")
      AppExtras.boxSlotOf(box.code) = n
      n
    })
    AppExtras.boxDraw(slot) = draw
    fl.Fl_set_box_type_cb(box.code, AppExtras.boxTrampolines(slot), dx, dy, dw, dh)
  def frameBorderRadiusMax: Int = { App.checkThread(); fl.Fl_box_border_radius_max() }
  /** Max corner radius of the rounded box types. */
  def frameBorderRadiusMax_=(px: Int): Unit = setFrameBorderRadiusMax(px)
  def setFrameBorderRadiusMax(px: Int): Unit = { App.checkThread(); fl.Fl_set_box_border_radius_max(px) }
  def frameShadowWidth: Int = { App.checkThread(); fl.Fl_box_shadow_width() }
  def frameShadowWidth_=(px: Int): Unit = setFrameShadowWidth(px)
  def setFrameShadowWidth(px: Int): Unit = { App.checkThread(); fl.Fl_set_box_shadow_width(px) }
  def contrastLevel: Int = { App.checkThread(); fl.Fl_contrast_level() }
  def contrastLevel_=(level: Int): Unit = setContrastLevel(level)
  def setContrastLevel(level: Int): Unit = { App.checkThread(); fl.Fl_set_contrast_level(level) }
  /** The algorithm `Color.contrast` and FLTK's own label colors use
    * (`fl_contrast_mode`). Each mode keeps its own [[contrastLevel]]: set the
    * mode first.
    */
  def contrastMode: ContrastMode = { App.checkThread(); ContrastMode(fl.Fl_contrast_mode()) }
  def contrastMode_=(m: ContrastMode): Unit = setContrastMode(m)
  def setContrastMode(m: ContrastMode): Unit = { App.checkThread(); fl.Fl_set_contrast_mode(m.code) }
  /** The function `ContrastMode.Custom` uses, `(fg, bg, context, size) => color`
    * (`fl_contrast_function`); one for the program. FLTK 1.4 passes 0 for
    * `context` and `size` from its own calls, and so does `Color.contrast`
    * (cfltk's `Fl_contrast` has no such arguments). If `f` throws, the error is
    * reported and `fg` used.
    */
  def setContrastFunction(f: (Color, Color, Int, Int) => Color): Unit =
    App.checkThread()
    AppExtras.contrastFn = f
    fl.Fl_set_contrast_function(AppExtras.contrastTrampoline)

  // --- fonts ---
  private var defaultFace: CString = null // font 0's own face, before any setFont
  /** Makes `f` the default font: font 0 (`Font.Helvetica`, which labels and
    * texts use unless told otherwise) gets `f`'s face. Anything that asks for
    * `Font.Helvetica` by name gets it too; `setFont(Font.Helvetica)` puts the
    * original back. No other font changes.
    *
    * (Rust's `app::set_font`, which this used to copy, also overwrote font 15
    * and gave `f`'s slot a wrong face from the second call on: FINDINGS §11.)
    */
  def setFont(f: Font): Unit =
    App.checkThread()
    if defaultFace == null then defaultFace = fl.Fl_get_font(0)
    // FLTK keeps the name pointer; both are FLTK's own, kept for good.
    fl.Fl_set_font2(0, if f.code == 0 then defaultFace else fl.Fl_get_font(f.code))
  /** Default size of labels and texts (FLTK's FL_NORMAL_SIZE). */
  def fontSize: Int = { App.checkThread(); fl.Fl_font_size() }
  def fontSize_=(px: Int): Unit = setFontSize(px)
  def setFontSize(px: Int): Unit = { App.checkThread(); fl.Fl_set_font_size(px) }
  /** Loads the system's fonts into FLTK's table (all of them for "", or the
    * X11 pattern); returns the number of fonts in the table.
    */
  def setFonts(pattern: String = ""): Int =
    App.checkThread()
    val n = if pattern.isEmpty then fl.Fl_set_fonts(null) else Zone(fl.Fl_set_fonts(toCString(pattern)))
    Font.tableHolds(n)
    n
  def loadSystemFonts(): Int = setFonts()
  /** Names of the fonts in FLTK's table, by index. */
  def fonts: IndexedSeq[String] = Font.all
  def fontCount: Int = Font.count
  def fontName(index: Int): Option[String] = fonts.lift(index)
  def fontIndex(name: String): Option[Int] = fonts.indexOf(name) match
    case -1 => None
    case i  => Some(i)
  /** FLTK's internal name of font `f` (`Fl::get_font`). */
  def getFont(f: Font): String = { App.checkThread(); val c = fl.Fl_get_font(f.code); if c == null then "" else fromCString(c) }
  def getFontName(f: Font): String = f.fontName
  /** Sizes font `f` exists in; a single 0 means any size (scalable). */
  def getFontSizes(f: Font): IndexedSeq[Int] =
    App.checkThread()
    Zone {
      val pp = alloc[Ptr[CInt]](1)
      val n  = fl.Fl_get_font_sizes(f.code, pp)
      val a  = !pp
      if a == null then IndexedSeq.empty else (0 until n).map(i => a(i))
    }
  /** Makes a font file usable by FLTK (by its family name). True if loaded. */
  def loadFont(path: String): Boolean = { App.checkThread(); Zone(fl.Fl_load_font(toCString(path))) > 0 }
  def unloadFont(path: String): Unit = { App.checkThread(); Zone(fl.Fl_unload_font(toCString(path))) }

  // --- widget ids (Rust's with_id / widget_from_id) ---
  private[fltk] val ids = mutable.HashMap.empty[String, Widget]
  private[fltk] def setWidgetId(w: Widget, id: String): Unit =
    w.check()
    ids(id) = w
    w.onDelete(() => if ids.get(id).contains(w) then ids.remove(id))
  /** The live widget given `id` with `withId`, if it is a `T`. */
  def widgetFromId[T <: Widget](id: String)(using ct: ClassTag[T]): Option[T] =
    App.checkThread()
    ids.get(id).filter(w => !w.isDeleted && ct.runtimeClass.isInstance(w)).map(_.asInstanceOf[T])

private[fltk] object AppExtras:
  var contrastFn: (Color, Color, Int, Int) => Color = (fg, _, _, _) => fg
  val contrastTrampoline: CFuncPtr4[CUnsignedInt, CUnsignedInt, CInt, CInt, CUnsignedInt] =
    CFuncPtr4.fromScalaFunction { (fg: CUnsignedInt, bg: CUnsignedInt, context: CInt, size: CInt) =>
      Callbacks.guard(fg)(contrastFn(Color(fg.toInt), Color(bg.toInt), context, size).code.toUInt)
    }
  /** How many box types [[AppExtras.setFrameTypeCb]] can set. */
  final val BoxSlots = 32
  val boxSlotOf = mutable.HashMap.empty[Int, Int]
  val boxDraw   = new Array[(Int, Int, Int, Int, Color) => Unit](BoxSlots)
  private def drawBox(slot: Int, x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt): Unit =
    Callbacks.guard(())(boxDraw(slot)(x, y, w, h, Color(c.toInt)))
  // One C function per slot: FLTK passes no data to a box drawing function.
  val boxTrampolines: Array[CFuncPtr5[CInt, CInt, CInt, CInt, CUnsignedInt, Unit]] = Array(
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(0, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(1, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(2, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(3, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(4, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(5, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(6, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(7, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(8, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(9, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(10, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(11, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(12, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(13, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(14, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(15, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(16, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(17, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(18, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(19, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(20, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(21, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(22, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(23, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(24, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(25, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(26, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(27, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(28, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(29, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(30, x, y, w, h, c)),
    CFuncPtr5.fromScalaFunction((x: CInt, y: CInt, w: CInt, h: CInt, c: CUnsignedInt) => drawBox(31, x, y, w, h, c)),
  )
  val dispatchTrampoline: CFuncPtr2[CInt, Ptr[Byte], CInt] = CFuncPtr2.fromScalaFunction { (e: CInt, w: Ptr[Byte]) =>
    Callbacks.guard(0)(App.dispatch(e, w))
  }
  val globalHandler: CFuncPtr1[CInt, CInt] = CFuncPtr1.fromScalaFunction { (e: CInt) =>
    Callbacks.guard(0)(if App.fireHandlers(Event(e)) then 1 else 0)
  }

/** A malloc'd, NUL-terminated UTF-8 copy of `s`, for C APIs that keep the
  * pointer (the caller owns it: `stdlib.free` it, or keep it for good).
  */
private[fltk] def mallocCString(s: String): CString =
  val bytes = s.getBytes(java.nio.charset.StandardCharsets.UTF_8)
  val c     = scala.scalanative.libc.stdlib.malloc(bytes.length + 1).asInstanceOf[CString]
  var i     = 0
  while i < bytes.length do { c(i) = bytes(i); i += 1 }
  c(bytes.length) = 0.toByte
  c

/** FLTK's global options (`Fl::Fl_Option`, in FLTK's order: the ordinal is
  * FLTK's value).
  */
enum AppOption:
  /** Moving the text cursor past the end of a text widget moves the focus to
    * the next one (FLTK's old behaviour; off by default).
    */
  case ArrowFocus
  /** Draw a dotted focus box (on by default). Off also disables keyboard navigation. */
  case VisibleFocus
  /** Drag and drop of text from text widgets (on by default). */
  case DndText
  /** Show tooltips (on by default). */
  case ShowTooltips
  /** Linux/Unix only: GTK file dialogs. */
  case FnfcUsesGtk
  /** Wayland/X11 only: Zenity file dialogs. */
  case FnfcUsesZenity
  /** Wayland/X11 only: kdialog file dialogs. */
  case FnfcUsesKdialog
  /** Linux/Unix only: the GTK printer dialog. */
  case PrinterUsesGtk
  /** Show the zoom factor in a transient window when it changes (on by default). */
  case ShowScaling
  /** Ctrl and the '+' key zoom in without Shift (no effect on macOS). */
  case SimpleZoomShortcut
