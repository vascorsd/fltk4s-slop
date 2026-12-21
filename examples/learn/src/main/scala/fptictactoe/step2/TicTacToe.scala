// Tic-tac-toe in the fp layer, step 2 of the scala-native-fltk tutorial (docs/manual/tutorial-mvu.md). CC0-1.0: copy freely.

package fptictactoe.step2

import cats.effect.{IO, Resource}
import cats.syntax.all.*
import fs2.Stream

import fltk.effect.*

/** Step 2: a view that changes only what changed, in one GUI-thread call,
  * and shows the winning line.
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
      mvu     <- Mvu(Game(), Stream.emits(clicks :+ fresh).parJoinUnbounded)(update)(view(gui, squares, status))
    yield Ui(window, squares, status, newGame, mvu)

  // ANCHOR: view
  val Winning = fltk.Color.rgb(255, 230, 120)

  /** What square `i` shows: its mark, and whether it's in the winning line. */
  def square(game: Game, i: Int): (Option[Player], Boolean) =
    (game.board(i), Board.winningLine(game.board).exists(_.contains(i)))

  /** The view: each square and the status are written only if their part of
    * the model changed (all of them the first time), all in one `gui.exec`.
    */
  def view(gui: Gui, squares: Vector[Button], status: Frame)(prev: Option[Game], game: Game): IO[Unit] =
    val writeSquares = for (b, i) <- squares.zipWithIndex yield
      View.field(prev, game)(square(_, i)) { (mark, winning) =>
        val core = b.core // the fltk.Button: we're on the GUI thread here
        core.label = mark.fold("")(_.toString)
        core.color = if winning then Winning else fltk.Color.Background
        core.redraw()
      }
    View(gui)(writeSquares :+ View.field(prev, game)(_.status)(s => status.core.label = s)*)
  // ANCHOR_END: view

  def run(gui: Gui): IO[Unit] =
    ui(gui).use(ui => IO.race(ui.window.closeRequested, ui.mvu.failed).void)
