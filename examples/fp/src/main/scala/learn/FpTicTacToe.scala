// Checks of the fp tutorial programs in examples/learn (docs/manual/tutorial-mvu.md). CC0-1.0.

package learn

import cats.effect.{IO, Resource}
import cats.syntax.all.*
import scala.concurrent.duration.*

import fltk.App
import fltk.effect.*
import harness.Check
import _root_.fptictactoe.{step1, step2, step3, step4}

/** Helpers for the fp tutorial checks. */
object Tutorial:
  /** `w` and every widget inside it. */
  def tree(w: fltk.Widget): List[fltk.Widget] = w :: (w match
    case g: fltk.GroupExt => g.children.toList.flatMap(tree)
    case _                => Nil)

  /** Presses the button labelled `label` of the dialog that opens next: a
    * fiber waits for a modal window, then presses it on the GUI thread
    * (`gui.exec` runs inside the dialog's event loop). Only the dialog's
    * buttons: the main window may have one with the same label.
    */
  def answer(gui: Gui, label: String): IO[Unit] =
    val press = gui.exec {
      App.modal.toList.flatMap(tree).find(_.label == label).exists { w => w.doCallback(); true }
    }
    (IO.sleep(20.millis) >> press).iterateUntil(identity).timeout(5.seconds).start.void

  def labels(squares: Vector[Button]): IO[String] = squares.traverse(_.label).map(_.mkString(","))

/** Tic-tac-toe in fp, step 1: model, update, view. */
object FpTicTacToe1 extends harness.FpExample:
  def name    = "learn/fptictactoe/step1"
  def mirrors = None
  type Ui = step1.TicTacToe.Ui
  def ui(gui: Gui) = step1.TicTacToe.ui(gui)
  def awaitDone(ui: Ui) = IO.race(ui.window.closeRequested, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import step1.*
    import ui.*
    // The update alone, no window.
    val moves = List(0, 3, 1, 4, 2).map(Msg.Play(_))
    val won   = moves.foldLeft(Game())(update)
    for
      _ <- Check(won.winner.contains(Player.X) && won.status == "Winner: X", won.status)
      _ <- Check(update(won, Msg.Play(8)) == won && update(Game(), Msg.Play(0)).next == Player.O, "illegal moves")
      // The window: clicks become moves.
      _ <- mvu.after(squares(4).click)
      _ <- mvu.after(squares(4).click) // taken: nothing changes, but it's still a message
      g <- mvu.after(squares(0).click)
      l <- Tutorial.labels(squares)
      s <- status.label
      _ <- Check(l == "O,,,,X,,,," && s == "Next: X" && g.next == Player.X, s"$l / $s")
      _ <- mvu.after(newGame.click)
      l <- Tutorial.labels(squares)
      _ <- Check(l == ",,,,,,,,", s"new game: $l")
    yield ()

/** Tic-tac-toe in fp, step 2: a view that writes only what changed. */
object FpTicTacToe2 extends harness.FpExample:
  def name    = "learn/fptictactoe/step2"
  def mirrors = None
  type Ui = step2.TicTacToe.Ui
  def ui(gui: Gui) = step2.TicTacToe.ui(gui)
  def awaitDone(ui: Ui) = IO.race(ui.window.closeRequested, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      _ <- List(0, 3, 1, 4, 2).traverse_(i => mvu.after(squares(i).click))
      l <- Tutorial.labels(squares)
      s <- status.label
      c <- squares.traverse(_.exec(_.color))
      _ <- Check(l == "X,X,X,O,O,,,," && s == "Winner: X", s"$l / $s")
      _ <- Check(c.take(3).forall(_ == step2.TicTacToe.Winning) && c.drop(3).forall(_ == fltk.Color.Background),
             s"winning colours $c")
      // A move after the end changes nothing, so the view writes nothing.
      before <- gui.exec(squares(8).core.label)
      _      <- mvu.after(squares(8).click)
      after  <- gui.exec(squares(8).core.label)
      _      <- Check(before == "" && after == "", s"a move after the win: '$after'")
    yield ()

/** Tic-tac-toe in fp, step 3: the computer answers after a pause. */
object FpTicTacToe3 extends harness.FpExample:
  def name    = "learn/fptictactoe/step3"
  def mirrors = None
  type Ui = step3.TicTacToe.Ui
  def ui(gui: Gui) = step3.TicTacToe.ui(gui)
  def awaitDone(ui: Ui) = IO.race(ui.window.closeRequested, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import step3.*
    import ui.*
    val b: Board = Vector(Some(Player.X), Some(Player.X), None, Some(Player.O), Some(Player.O), None, None, None, None)
    for
      _ <- Check(computerMove(b).contains(5), "O wins first")
      _ <- Check(computerMove(b.updated(5, Some(Player.X))).contains(2), "O blocks")
      _ <- Check(update(Game(), Msg.Computer) == Game(), "a late Computer message played")
      _ <- mvu.after(squares(0).click)
      _ <- mvu.after(squares(1).click) // O's turn: the person can't play it
      l <- Tutorial.labels(squares)
      _ <- Check(l == "X,,,,,,,,", s"before the computer: $l")
      // The computer's message arrives by itself, half a second later.
      _ <- Check.eventually(Tutorial.labels(squares).flatMap(l => Check(l == "X,,,,O,,,,", l)), 3.seconds)
      _ <- mvu.after(squares(1).click)
      _ <- Check.eventually(Tutorial.labels(squares).flatMap(l => Check(l == "X,X,O,,O,,,,", s"no block: $l")), 3.seconds)
    yield ()

/** Tic-tac-toe in fp, step 4: questions before losing a game, in a Loop.
  * Answers the real dialogs.
  */
object FpTicTacToe4 extends harness.FpExample:
  def name    = "learn/fptictactoe/step4"
  def mirrors = None
  type Ui = step4.TicTacToe.Ui
  def ui(gui: Gui) = step4.TicTacToe.ui(gui)
  def awaitDone(ui: Ui) = IO.race(ui.done.get, ui.loop.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      // Nothing played: New game doesn't ask.
      _ <- loop.after(newGame.click)
      _ <- loop.after(squares(0).click)
      _ <- Check.eventually(Tutorial.labels(squares).flatMap(l => Check(l == "X,,,,O,,,,", l)), 3.seconds)
      // Keep playing: the game stays.
      _ <- Tutorial.answer(gui, "Keep playing")
      _ <- loop.after(newGame.click)
      l <- Tutorial.labels(squares)
      _ <- Check(l == "X,,,,O,,,,", s"Keep playing cleared the board: $l")
      // Close, Keep playing: still running.
      _ <- Tutorial.answer(gui, "Keep playing")
      _ <- loop.after(window.trigger)
      d <- done.tryGet
      _ <- Check(d.isEmpty, "closing without asking")
      // New game: cleared.
      _ <- Tutorial.answer(gui, "New game")
      g <- loop.after(newGame.click)
      _ <- Check(g == step4.Game(), s"New game: $g")
      // Close with nothing played: done, without a question.
      _ <- loop.after(window.trigger)
      d <- done.tryGet
      _ <- Check(d.isDefined, "Close didn't end the program")
    yield ()
