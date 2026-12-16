package fltk.effect

import cats.effect.{IO, Resource}
import fs2.{Pipe, Stream}

import fltk.{App, EventInfo}

/** A widget for cats-effect code: every operation is an `IO`, every event
  * source is an fs2 `Stream`. Wraps a `fltk` core widget `W`.
  *
  * Pattern: widgets are `Resource`s created from their parent group, so they're
  * always released (deleted) before their parent.
  */
sealed abstract class Widget[+W <: fltk.Widget] private[effect] (val gui: Gui, private[effect] val underlying: W):
  // Constructed on the GUI thread (inside gui.exec), so wiring is safe here.
  private val eventHub = Hub[EventInfo](gui)
  underlying.handle { (_, _) =>
    if eventHub.hasSubscribers then eventHub.emit(App.eventInfo())
    false // observe only: the widget still handles the event as usual
  }
  underlying.onDelete(() => closeHubs())
  protected def closeHubs(): Unit = eventHub.close()

  /** Runs `f` with the core widget, on the GUI thread. Gives access to the
    * whole synchronous API, e.g. `button.exec(_.labelFont = Font.Courier)`.
    */
  final def exec[A](f: W => A): IO[A] = gui.exec(f(underlying))

  final def label: IO[String]                 = exec(_.label)
  final def setLabel(s: String): IO[Unit]     = exec(_.label = s)
  final def setLabelSize(px: Int): IO[Unit]   = exec(_.labelSize = px)
  final def setLabelColor(c: fltk.Color): IO[Unit] = exec(_.labelColor = c)
  final def setLabelFont(f: fltk.Font): IO[Unit]   = exec(_.labelFont = f)
  final def setColor(c: fltk.Color): IO[Unit] = exec(_.color = c)
  final def setBox(b: fltk.BoxType): IO[Unit] = exec(_.box = b)
  final def setAlign(a: fltk.Align): IO[Unit] = exec(_.align = a)
  final def setTooltip(s: String): IO[Unit]   = exec(_.tooltip = s)
  final def setActive(on: Boolean): IO[Unit]  = exec(_.active = on)
  final def show: IO[Unit]                    = exec(_.show())
  final def hide: IO[Unit]                    = exec(_.hide())
  final def resize(x: Int, y: Int, w: Int, h: Int): IO[Unit] = exec(_.resize(x, y, w, h))

  /** Sink: sets the label to every string flowing through. */
  final def labels: Pipe[IO, String, Nothing] = _.foreach(setLabel)

  /** Every low-level event this widget receives (mouse, keys, focus, ...). */
  final def events: Stream[IO, EventInfo] = eventHub.stream

  private[effect] final def delete: IO[Unit] = exec(w => if !w.isDeleted then w.delete())

/** A widget that contains others. Children are created as nested resources. */
sealed abstract class Group[+G <: fltk.GroupExt] private[effect] (gui: Gui, g: G)
    extends Widget[G](gui, g):

  def frame(x: Int, y: Int, w: Int, h: Int, label: String = ""): Resource[IO, Frame] =
    child(Frame(gui, fltk.Frame(x, y, w, h, label)))

  def button(x: Int, y: Int, w: Int, h: Int, label: String = ""): Resource[IO, Button] =
    child(Button(gui, fltk.Button(x, y, w, h, label)))

  def input(x: Int, y: Int, w: Int, h: Int, label: String = ""): Resource[IO, Input] =
    child(Input(gui, fltk.Input(x, y, w, h, label)))

  private def child[C <: Widget[fltk.Widget]](create: => C): Resource[IO, C] =
    Resource.make(gui.exec {
      // Created with no current group (FLTK would otherwise add it to whatever
      // group is open), wired, then added explicitly.
      val c = fltk.Group.unparented(create)
      underlying.add(c.underlying)
      c
    })(_.delete)

final class Window private[effect] (gui: Gui, u: fltk.Window)
    extends Group[fltk.Window](gui, u):
  private val closeHub = Hub[Unit](gui)
  u.setCallback { _ =>
    // Nobody listening: behave like plain FLTK (hide). Otherwise it's your call.
    if closeHub.hasSubscribers then closeHub.emit(()) else u.hide()
  }
  override protected def closeHubs(): Unit = { closeHub.close(); super.closeHubs() }

  /** The user asked to close the window (close button, Esc). The window is NOT
    * closed for you: decide what to do (e.g. confirm, then end the program).
    */
  def closeRequests: Stream[IO, Unit] = closeHub.stream

  /** Completes on the next close request. */
  def closeRequested: IO[Unit] = closeRequests.head.compile.drain

final class Frame private[effect] (gui: Gui, u: fltk.Frame) extends Widget[fltk.Frame](gui, u)

final class Button private[effect] (gui: Gui, u: fltk.Button)
    extends Widget[fltk.Button](gui, u):
  private val clickHub = Hub[Unit](gui)
  u.setCallback(_ => clickHub.emit(()))
  override protected def closeHubs(): Unit = { clickHub.close(); super.closeHubs() }

  def clicks: Stream[IO, Unit] = clickHub.stream

  /** Clicks it programmatically (emits on `clicks`). */
  def click: IO[Unit] = exec(_.doCallback())

final class Input private[effect] (gui: Gui, u: fltk.Input)
    extends Widget[fltk.Input](gui, u):
  private val changeHub = Hub[String](gui)
  u.when = fltk.CallbackTrigger.Changed
  u.setCallback(in => changeHub.emit(in.value)) // snapshot, taken on the GUI thread
  override protected def closeHubs(): Unit = { changeHub.close(); super.closeHubs() }

  /** The text after every edit. */
  def changes: Stream[IO, String] = changeHub.stream

  def value: IO[String]               = exec(_.value)
  def setValue(s: String): IO[Unit]   = exec(_.value = s)
