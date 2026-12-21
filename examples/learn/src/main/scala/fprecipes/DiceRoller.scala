// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package fprecipes

import cats.effect.{IO, Resource}
import cats.effect.std.Random
import scala.concurrent.duration.*

import fltk.effect.*

/** Model / update / view on the GUI thread (`Mvu.sync`): a click is handled
  * inside its callback, so when the callback returns the Roll button is
  * already inactive, and a second click can't start a second roll. The roll
  * itself is a command: an effect whose result comes back as a message.
  */
object DiceRoller extends FltkApp.Simple:
  final case class Model(rolling: Boolean = false, last: Option[Int] = None, history: List[Int] = Nil)

  enum Msg:
    case Roll
    case Rolled(n: Int)

  def update(random: Random[IO])(m: Model, msg: Msg): (Model, Cmd[Msg]) = msg match
    case Msg.Roll if m.rolling => (m, Cmd.none)
    case Msg.Roll              =>
      (m.copy(rolling = true), Cmd.perform(IO.sleep(400.millis) >> random.betweenInt(1, 7).map(Msg.Rolled(_))))
    case Msg.Rolled(n)         => (Model(rolling = false, Some(n), (n :: m.history).take(10)), Cmd.none)

  final case class Ui(window: Window, face: Frame, roll: Button, history: Frame, mvu: SyncMvu[Model, Msg])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      window  <- gui.window(260, 170, "Dice")
      face    <- window.frame(10, 10, 240, 80)
      roll    <- window.button(80, 100, 100, 30, "Roll")
      history <- window.frame(10, 135, 240, 25)
      _       <- Resource.eval(face.setLabelSize(48) >> window.show)
      random  <- Resource.eval(Random.scalaUtilRandom[IO])
      // The view is core code, run on the GUI thread right after update.
      view     = (prev: Option[Model], m: Model) =>
                   roll.core.active = !m.rolling
                   face.core.label = if m.rolling then "..." else m.last.fold("?")(_.toString)
                   history.core.label = m.history.mkString(" ")
      mvu     <- Mvu.sync(gui, Model())(update(random))(view)
      _       <- Resource.eval(roll.exec(_.setCallback(_ => mvu.dispatch(Msg.Roll))))
    yield Ui(window, face, roll, history, mvu)

  def run(gui: Gui): IO[Unit] =
    ui(gui).use(ui => IO.race(ui.window.closeRequested, ui.mvu.failed).void)
