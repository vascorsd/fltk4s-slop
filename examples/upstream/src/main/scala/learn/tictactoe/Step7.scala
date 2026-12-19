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
  override def minSmokeSeconds = 4.0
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
        // The list: the start and one line per round.
        val list = Find.all[HoldBrowser].head
        def lines = (1 to list.size).flatMap(list.text).mkString("|")
        val all = "Game start|1. X 1, O 5|2. X 2, O 3"
        assert(lines == all, lines)
        // Choosing a past line only shows that board: no line is lost and
        // the computer doesn't play.
        list.select(2); list.doCallback()
        assert(labels == "X,,,,O,,,,", s"line 2 didn't show its board: $labels")
        App.addTimeout(0.8) { _ =>
          assert(labels == "X,,,,O,,,," && lines == all, s"looking back changed the game: $labels / $lines")
          list.select(3); list.doCallback()
          assert(labels == "X,X,O,,O,,,,", labels)
          // Playing from a past board drops the rounds after it.
          list.select(2); list.doCallback()
          squares(8).doCallback()
          assert(lines == "Game start|1. X 1, O 5|2. X 9", lines)
          App.addTimeout(0.8) { _ =>
            assert(lines.startsWith("Game start|1. X 1, O 5|2. X 9, O "), s"no answer: $lines")
            checked = true
          }
        }
      }
    }
