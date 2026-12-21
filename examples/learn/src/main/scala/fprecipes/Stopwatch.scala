// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package fprecipes

import cats.effect.{IO, Resource}
import fs2.Stream
import scala.concurrent.duration.*

import fltk.effect.*

/** A stopwatch as model / update / view, with a timer that runs only while
  * the model says so: `Mvu.withSubscriptions` starts the "tick" stream when
  * the watch starts and cancels it when it stops.
  */
object Stopwatch extends FltkApp.Simple:
  final case class Model(running: Boolean = false, tenths: Long = 0)

  enum Msg:
    case StartStop, Reset, Tick

  def update(m: Model, msg: Msg): Model = msg match
    case Msg.StartStop => m.copy(running = !m.running)
    case Msg.Reset     => m.copy(tenths = 0)
    // A tick sent just before the watch stopped can arrive after: ignore it.
    case Msg.Tick      => if m.running then m.copy(tenths = m.tenths + 1) else m

  /** The streams that should run for model `m`, by name. */
  def subscriptions(m: Model): Map[String, Stream[IO, Msg]] =
    if m.running then Map("tick" -> Stream.fixedRate[IO](100.millis).as(Msg.Tick)) else Map.empty

  def time(tenths: Long): String = f"${tenths / 600}%02d:${tenths / 10 % 60}%02d.${tenths % 10}"

  final case class Ui(window: Window, shown: Frame, startStop: Button, reset: Button, mvu: Mvu[Model])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      window    <- gui.window(260, 130, "Stopwatch")
      shown     <- window.frame(10, 10, 240, 60)
      startStop <- window.button(10, 80, 115, 36)
      reset     <- window.button(135, 80, 115, 36, "Reset")
      _         <- Resource.eval(shown.setLabelSize(36) >> window.show)
      starts    <- startStop.subscribeCallbacks(_ => Msg.StartStop)
      resets    <- reset.subscribeCallbacks(_ => Msg.Reset)
      view       = (prev: Option[Model], m: Model) =>
                     View(gui)(
                       View.field(prev, m)(_.tenths)(t => shown.core.label = time(t)),
                       View.field(prev, m)(_.running)(r => startStop.core.label = if r then "Stop" else "Start"),
                     )
      mvu       <- Mvu.withSubscriptions(Model(), starts.merge(resets))(update)(view)(subscriptions)
    yield Ui(window, shown, startStop, reset, mvu)

  def run(gui: Gui): IO[Unit] =
    ui(gui).use(ui => IO.race(ui.window.closeRequested, ui.mvu.failed).void)
