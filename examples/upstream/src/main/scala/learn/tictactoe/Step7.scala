package learn.tictactoe

import fltk.*
import harness.Find
import _root_.tictactoe.{step7 => step}

/** Tic-tac-toe, step 7: highlights, a scheme and a computer opponent. */
object Step7 extends harness.Example:
  def source = harness.Source.tutorial("tictactoe/step7", "Tic-tac-toe, step 7: highlights, a scheme and a computer opponent")
  def run(): Unit = step.TicTacToe.main(Array.empty)

  private def squares = Find.all[Button].take(9)
  private def labels  = squares.map(_.label).mkString(",")
  private def status  = Find.all[Frame].head
  private var checked = false
  override def minSmokeSeconds = 2.5
  override def finalCheck(): Unit = assert(checked, "the computer's moves weren't checked")

  override def selfTest(): Unit =
    import step.{Board, Player}
    import Player.*
    val b: Board = Vector(Some(X), Some(X), None, Some(O), Some(O), None, None, None, None)
    assert(step.TicTacToe.computerMove(b, O).contains(5), "O wins first")
    assert(step.TicTacToe.computerMove(b, X).contains(2), "X wins first")
    assert(step.TicTacToe.computerMove(Board.empty.updated(4, Some(X)), O).contains(0), "a corner")
    squares(0).doCallback()
    squares(1).doCallback() // the computer's turn: ignored
    assert(labels == "X,,,,,,,,", labels)
    // The computer plays half a second later, from a timer.
    App.addTimeout(0.8) { _ =>
      assert(squares(4).label == "O", s"the computer didn't take the centre: $labels")
      squares(1).doCallback() // X threatens the top row
      App.addTimeout(0.8) { _ =>
        assert(squares(2).label == "O", s"the computer didn't block: $labels")
        checked = true
      }
    }
