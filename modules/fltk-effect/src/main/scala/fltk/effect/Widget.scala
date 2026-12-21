package fltk.effect

import cats.effect.{IO, Resource}
import fs2.{Pipe, Stream}

import fltk.{App, CallbackTrigger, Event, EventInfo}

/** Any `fltk` core widget `W`, for cats-effect code: every operation is an
  * `IO`, every event source is an fs2 `Stream`.
  *
  * Made by [[Gui.window]], by a group's `child` (or `button`, `frame`,
  * `input`), or with [[Gui.wrap]] for a widget built by core code. There is
  * one per core widget.
  *
  * Widgets are `Resource`s created from their parent group, so they're always
  * released (deleted) before their parent. When a widget is deleted (by its
  * resource, its parent or FLTK) its streams end.
  *
  * The effect layer owns the widget's callback once something subscribes to
  * [[callbacks]], and its `handle` hook once something subscribes to
  * [[events]] or to claimed events (`subscribeClaimedEvents`,
  * `subscribeHandledEvents`): don't set those two on the core widget
  * yourself. `events` and claimed events can't share a widget: subscribing
  * to one while the other has the hook fails with IllegalStateException.
  * `events` gives the hook back when its last subscription is released.
  */
final class Widget[+W <: fltk.Widget] private[effect] (val gui: Gui, w: W):
  // Constructed on the GUI thread (by Gui.wrap), so wiring is safe here.
  private val callbackHub = Hub[Unit](gui)
  private val eventHub    = Hub[Event](gui)
  private var callbackSet = false // GUI thread
  // GUI thread. The `handle` hook has one owner: `events` (while it has
  // subscribers) or a claimed-events subscription (while acquired).
  private[effect] var handleSet = false
  private[effect] var claimed   = false
  w.onDelete { () => callbackHub.close(); eventHub.close() }
  eventHub.whenEmpty(removeHandle())

  /** The core widget. Every core call checks that it runs on the GUI thread,
    * so only use it inside `exec` (yours or another widget's), e.g.
    * `flex.exec(_.fixed(label.core, 110))`.
    */
  def core: W = w

  /** Runs `f` with the core widget, on the GUI thread. Gives access to the
    * whole synchronous API, e.g. `button.exec(_.labelFont = Font.Courier)`.
    */
  def exec[A](f: W => A): IO[A] = gui.exec(f(w))

  def label: IO[String]                       = exec(_.label)
  def setLabel(s: String): IO[Unit]           = exec(_.label = s)
  def setLabelSize(px: Int): IO[Unit]         = exec(_.labelSize = px)
  def setLabelColor(c: fltk.Color): IO[Unit]  = exec(_.labelColor = c)
  def setLabelFont(f: fltk.Font): IO[Unit]    = exec(_.labelFont = f)
  def setColor(c: fltk.Color): IO[Unit]       = exec(x => { x.color = c; x.redraw() })
  def setBox(b: fltk.BoxType): IO[Unit]       = exec(_.box = b)
  def setAlign(a: fltk.Align): IO[Unit]       = exec(_.align = a)
  def setTooltip(s: String): IO[Unit]         = exec(_.tooltip = s)
  def setActive(on: Boolean): IO[Unit]        = exec(_.active = on)
  def show: IO[Unit]                          = exec(_.show())
  def hide: IO[Unit]                          = exec(_.hide())
  def redraw: IO[Unit]                        = exec(_.redraw())
  def resize(x: Int, y: Int, w: Int, h: Int): IO[Unit] = exec(_.resize(x, y, w, h))

  /** Sink: sets the label to every string flowing through. */
  def labels: Pipe[IO, String, Nothing] = _.foreach(setLabel)

  // --- callbacks ----------------------------------------------------------------

  /** The widget's callback (button pressed, input edited, browser line
    * picked, window close requested...): `snapshot` runs on the GUI thread
    * when the callback starts and its result is emitted. Read the state you
    * need there, e.g. `slider.callbacks(_.value)`: later it may have changed.
    */
  def callbacks[A](snapshot: W => A): Stream[IO, A] =
    callbackHub.stream(_ => snapshot(w))(installCallback())

  /** [[callbacks]], already subscribed once the resource is acquired, so no
    * callback is missed between subscribing and pulling from the stream.
    * `buffering` says what's kept while the consumer is behind: everything
    * (the default), or only the newest (`Buffering.Latest`, for a slider
    * dragged faster than its values are used).
    */
  def subscribeCallbacks[A](snapshot: W => A, buffering: Buffering = Buffering.Unbounded): Resource[IO, Stream[IO, A]] =
    callbackHub.subscribe(_ => snapshot(w), buffering)(installCallback())

  /** Runs the callback as if the user did it (FLTK's `do_callback`). */
  def trigger: IO[Unit] = exec(_.doCallback())

  private def installCallback(): Unit =
    if !callbackSet then
      callbackSet = true
      w.setCallback { x =>
        if callbackHub.hasSubscribers then callbackHub.publish(())
        // Nobody listening: do what FLTK's default callback does (a window hides).
        else if x.isWindow then x.hide()
      }

  // --- low-level events -----------------------------------------------------------

  /** Every low-level event this widget receives (mouse, keys, focus, ...),
    * observed before the widget's own handling: that may run a nested event
    * loop (a menu popup) which changes FLTK's event state. The widget still
    * handles each event as usual. Widgets created from Scala only.
    */
  def events: Stream[IO, EventInfo] =
    eventHub.stream(snapshotEvent)(installHandle())

  /** [[events]], already subscribed once the resource is acquired. */
  def subscribeEvents: Resource[IO, Stream[IO, EventInfo]] =
    eventHub.subscribe(snapshotEvent)(installHandle())

  /** [[subscribeEvents]] with your own snapshot, run on the GUI thread when
    * the event arrives (like `callbacks`'s): read event state `EventInfo`
    * hasn't got there, e.g. `App.eventXRoot`. Later it has changed.
    * `buffering` says what's kept while the consumer is behind: for mouse
    * moves and drags, `Buffering.Latest` keeps memory flat and gives the
    * consumer the current position. Each subscription has its own: a
    * separate one for clicks still gets every click.
    */
  def subscribeEventsWith[A](snapshot: EventInfo => A, buffering: Buffering = Buffering.Unbounded)
      : Resource[IO, Stream[IO, A]] =
    eventHub.subscribe(e => snapshot(snapshotEvent(e)), buffering)(installHandle())

  // The event number comes from the hook: FLTK's global `Fl::event()` is only
  // the event being dispatched, not one sent with `handle(e)` directly.
  private def snapshotEvent(e: Event): EventInfo = App.eventInfo().copy(event = e)

  private def installHandle(): Unit =
    if claimed then
      throw IllegalStateException(s"$this: its handle hook is used by subscribeClaimedEvents/subscribeHandledEvents; events can't be subscribed at the same time")
    if !handleSet then
      handleSet = true
      // Our hook runs first and returns false, so FLTK's own handling then
      // runs and decides the result, exactly as without the hook.
      w.superHandleFirst(false)
      w.handle { (_, e) =>
        if eventHub.hasSubscribers then eventHub.publish(e)
        false
      }

  // The last `events` subscriber left: FLTK handles the widget's events
  // alone again, and the hook is free for a claimed-events subscription.
  private def removeHandle(): Unit =
    if handleSet then
      handleSet = false
      if !w.isDeleted then w.clearHandle()

  private[effect] def delete: IO[Unit] = exec(x => if !x.isDeleted then x.delete())

  override def toString: String = s"effect.Widget($w)"

// --- families --------------------------------------------------------------------

extension [G <: fltk.GroupExt](g: Widget[G])
  /** A child made by `create` (any core widget), added to this group and
    * deleted on release. A `Flex` is laid out again. (On macOS a
    * `SysMenuBar` isn't added: FLTK keeps it out of every group.)
    */
  def child[C <: fltk.Widget](create: => C): Resource[IO, Widget[C]] =
    Resource.make(g.gui.exec {
      // Created with this group as the current one (not whatever group is
      // open), so it is created inside its parent, as in core code. A window
      // created parentless is marked hidden by FLTK and so a subwindow
      // wouldn't be shown with its parent (regress/effect_child_window).
      val c = fltk.Group.unparented { fltk.Group.setCurrent(Some(g.core)); create }
      c match
        case cg: fltk.GroupExt => cg.end() // a new group begins itself
        case _                 => ()
      // On macOS FLTK takes a SysMenuBar out of its parent (its items go to
      // the system menu bar): don't put it back, or it takes space in the
      // window (and a Flex lays it out) where core code leaves none.
      val parentless = c.isInstanceOf[fltk.SysMenuBar] && scala.util.Properties.isMac
      if !parentless then g.core.add(c)
      g.core match
        case f: fltk.Flex => f.layout()
        case _            => ()
      g.gui.wrap(c)
    })(_.delete)

  def frame(x: Int, y: Int, w: Int, h: Int, label: String = ""): Resource[IO, Frame] =
    child(fltk.Frame(x, y, w, h, label))
  def button(x: Int, y: Int, w: Int, h: Int, label: String = ""): Resource[IO, Button] =
    child(fltk.Button(x, y, w, h, label))
  /** An input whose callback runs on every edit (see `changes`). */
  def input(x: Int, y: Int, w: Int, h: Int, label: String = ""): Resource[IO, Input] =
    child { val i = fltk.Input(x, y, w, h, label); i.when = CallbackTrigger.Changed; i }

extension [W <: fltk.WindowExt](w: Widget[W])
  /** The user asked to close the window (close button, Esc). While something
    * listens, the window is NOT closed for you: decide what to do (e.g.
    * confirm, then end the program). With no listener it hides, as in FLTK.
    */
  def closeRequests: Stream[IO, Unit] = w.callbacks(_ => ())
  /** Completes on the next close request. */
  def closeRequested: IO[Unit] = closeRequests.head.compile.drain

extension [B <: fltk.ButtonExt](b: Widget[B])
  def clicks: Stream[IO, Unit] = b.callbacks(_ => ())
  /** Clicks it programmatically (emits on `clicks`). */
  def click: IO[Unit] = b.trigger

extension [I <: fltk.InputExt](i: Widget[I])
  /** The text at every callback: after every edit if its `when` is
    * `Changed` (as for `input(...)`), else on Enter / leaving the field.
    */
  def changes: Stream[IO, String] = i.callbacks(_.value)
  def value: IO[String]             = i.exec(_.value)
  def setValue(s: String): IO[Unit] = i.exec(_.value = s)
