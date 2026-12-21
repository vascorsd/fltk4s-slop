// Tic-tac-toe in the fp layer, step 3 of the scala-native-fltk tutorial (docs/manual/tutorial-mvu.md). CC0-1.0: copy freely.

package fptictactoe.step3

import cats.effect.{IO, Resource}
import cats.effect.std.Supervisor
import scala.concurrent.duration.*
import cats.syntax.all.*
import fs2.Stream

import fltk.effect.*

/** Step 3: the computer plays O, half a second after the person's move. */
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
      // ANCHOR: computer
      // Messages that don't come from a widget: an Emitter is a stream the
      // program feeds. The Supervisor runs the timers as fibers, and cancels
      // them when the UI is released.
      later   <- Emitter[Msg]
      timers  <- Supervisor[IO]
      messages = Stream.emits(clicks :+ fresh :+ later.stream).parJoinUnbounded
      mvu     <- Mvu(Game(), messages)(update) { (prev, game) =>
                   view(gui, squares, status)(prev, game) >> computerTurn(timers, later)(game)
                 }
      // ANCHOR_END: computer
    yield Ui(window, squares, status, newGame, mvu)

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

  // ANCHOR: turn
  /** If it's the computer's turn, a message in half a second. Not a sleep in
    * the view: the view would hold up every message behind it.
    */
  def computerTurn(timers: Supervisor[IO], later: Emitter[Msg])(game: Game): IO[Unit] =
    if game.next == Player.O && !game.over then timers.supervise(IO.sleep(500.millis) >> later.send(Msg.Computer)).void
    else IO.unit
  // ANCHOR_END: turn

  def run(gui: Gui): IO[Unit] =
    ui(gui).use(ui => IO.race(ui.window.closeRequested, ui.mvu.failed).void)
