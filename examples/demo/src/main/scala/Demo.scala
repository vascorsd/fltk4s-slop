import cats.effect.{IO, Resource}
import cats.syntax.all.*
import fs2.Stream
import fs2.concurrent.SignallingRef
import scala.concurrent.duration.*

import fltk.effect.*

/** A small app in the Elm architecture (Model / Update / View), the usual
  * way to do GUIs functionally:
  *
  *   events (fs2 Streams) --> Msg --> update(model, msg) --> new Model --> view
  *
  *  - all state is ONE immutable value (`Model`);
  *  - everything that can happen is a `Msg`;
  *  - `update` is a pure function: all the logic, trivially testable;
  *  - `view` just copies the model onto the widgets.
  *
  * Compare with examples/plain (callbacks + mutable state).
  *
  *   sbt demo/run
  */
object Demo extends FltkApp.Simple:

  // ---- 1. Model ---------------------------------------------------------------
  final case class Model(
      name: String,
      greetings: Int,
      lastGreeted: Option[String],
      uptime: FiniteDuration,
      mouse: Option[(Int, Int)]
  )
  object Model:
    val initial = Model(name = "", greetings = 0, lastGreeted = None, uptime = Duration.Zero, mouse = None)

  // ---- 2. Messages ------------------------------------------------------------
  enum Msg:
    case NameEdited(text: String)
    case GreetClicked
    case ResetClicked
    case Tick(uptime: FiniteDuration)
    case MouseMoved(x: Int, y: Int)

  // ---- 3. Update: pure ------------------------------------------------------------
  def update(m: Model, msg: Msg): Model = msg match
    case Msg.NameEdited(text) => m.copy(name = text)
    case Msg.GreetClicked     => m.copy(greetings = m.greetings + 1, lastGreeted = Some(m.name.trim))
    case Msg.ResetClicked     => m.copy(greetings = 0, lastGreeted = None)
    case Msg.Tick(t)          => m.copy(uptime = t)
    case Msg.MouseMoved(x, y) => m.copy(mouse = Some(x -> y))

  // ---- 4. View: model -> widgets ------------------------------------------------
  final case class Ui(win: Window, status: Frame, name: Input, greeting: Frame, greet: Button, reset: Button)

  def view(ui: Ui)(m: Model): IO[Unit] =
    val mouse = m.mouse.fold("")((x, y) => s" · mouse at ($x, $y)")
    List(
      ui.status.setLabel(s"Running for ${m.uptime.toSeconds}s$mouse"),
      ui.greeting.setLabel(m.lastGreeted.fold("Nobody greeted yet")(n => s"Hello, $n! (#${m.greetings})")),
      ui.greet.setActive(m.name.trim.nonEmpty),
      ui.reset.setActive(m.greetings > 0)
    ).sequence_

  def layout(gui: Gui): Resource[IO, Ui] =
    for
      win      <- gui.window(380, 240, "Scala Native + FLTK + cats-effect + fs2")
      status   <- win.frame(10, 10, 360, 25)
      name     <- win.input(110, 50, 240, 30, "Your name:")
      greeting <- win.frame(10, 90, 360, 60)
      greet    <- win.button(80, 175, 100, 40, "Greet")
      reset    <- win.button(200, 175, 100, 40, "Reset")
      _        <- Resource.eval(greeting.setLabelSize(18) >> status.setLabelSize(12))
    yield Ui(win, status, name, greeting, greet, reset)

  // ---- 5. Wiring --------------------------------------------------------------------
  def run(gui: Gui): IO[Unit] =
    gui.setScheme(Scheme.Gtk) >> layout(gui).use { ui =>
      // Every source of change, as one stream of messages.
      val messages: Stream[IO, Msg] = Stream(
        ui.name.changes.map(Msg.NameEdited(_)),
        ui.greet.clicks.as(Msg.GreetClicked),
        ui.reset.clicks.as(Msg.ResetClicked),
        Stream.awakeEvery[IO](1.second).map(Msg.Tick(_)),
        ui.win.events.collect { case e if e.event == Event.Move => Msg.MouseMoved(e.x, e.y) }
      ).parJoinUnbounded

      // Closing the window asks first. The dialog is modal, but the rest of
      // the app (timer, rendering) keeps running while it's open.
      val quitConfirmed: IO[Unit] =
        ui.win.closeRequests
          .evalFilter(_ => gui.choice("Quit the demo?", "No", "Yes").map(_ == 1))
          .head
          .compile
          .drain

      for
        model <- SignallingRef[IO].of(Model.initial)
        _     <- ui.win.show
        _     <- messages
                   .evalMap(msg => model.update(update(_, msg)))
                   // `discrete` only yields the latest model: if updates come in
                   // faster than we draw, intermediate states are skipped.
                   .concurrently(model.discrete.evalMap(view(ui)))
                   .interruptWhen(quitConfirmed.attempt)
                   .compile
                   .drain
      yield ()
    }
