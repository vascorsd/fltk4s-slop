// Tic-tac-toe in the fp layer, step 1 of the scala-native-fltk tutorial (docs/manual/tutorial-mvu.md). CC0-1.0: copy freely.

package fptictactoe.step1

import cats.effect.{IO, Resource}
import cats.syntax.all.*
import fs2.Stream

import fltk.effect.*

/** Step 1: model, update, view. Clicks become messages, `update` makes the
  * next model from each, and `view` shows it.
  */
object TicTacToe extends FltkApp.Simple:
  final case class Ui(window: Window, squares: Vector[Button], status: Frame, newGame: Button, mvu: Mvu[Game])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      window  <- gui.window(300, 370, "Tic-tac-toe")
      // The layout is core code, run on the GUI thread.
      grid    <- window.child { val g = fltk.Grid(0, 0, 300, 300); g.setLayout(3, 3, 10, 5); g }
      squares <- (0 until 9).toVector.traverse { i =>
                   grid.child { val b = fltk.Button(); b.labelSize = 40; grid.core.setWidget(b, i / 3, i % 3); b }
                 }
      status  <- window.frame(10, 300, 180, 30)
      newGame <- window.button(200, 300, 90, 30, "New game")
      _       <- Resource.eval(status.setLabelSize(18) >> window.show)
      // One stream of messages: each square's clicks, and New game's.
      clicks  <- squares.zipWithIndex.traverse((b, i) => b.subscribeCallbacks(_ => Msg.Play(i)))
      fresh   <- newGame.subscribeCallbacks(_ => Msg.NewGame)
      mvu     <- Mvu(Game(), Stream.emits(clicks :+ fresh).parJoinUnbounded)(update)(view(squares, status))
    yield Ui(window, squares, status, newGame, mvu)

  /** The view: makes the widgets show `game`. This first one rewrites them all. */
  def view(squares: Vector[Button], status: Frame)(prev: Option[Game], game: Game): IO[Unit] =
    squares.zip(game.board).traverse_((b, sq) => b.setLabel(sq.fold("")(_.toString))) >>
      status.setLabel(game.status)

  def run(gui: Gui): IO[Unit] =
    ui(gui).use(ui => IO.race(ui.window.closeRequested, ui.mvu.failed).void)
