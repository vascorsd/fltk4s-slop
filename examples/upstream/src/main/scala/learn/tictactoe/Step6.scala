package learn.tictactoe

import fltk.*
import harness.Find
import _root_.tictactoe.{step6 => step}

/** Tic-tac-toe, step 6: history and going back in time. */
object Step6 extends harness.Example:
  def source = harness.Source.tutorial("tictactoe/step6", "Tic-tac-toe, step 6: history and going back in time")
  def run(): Unit = step.TicTacToe.main(Array.empty)

  private def squares = Find.all[Button].take(9)
  private def labels  = squares.map(_.label).mkString(",")
  private def status  = Find.all[Frame].head

  override def selfTest(): Unit =
    val moves = Find.all[HoldBrowser].head
    for i <- List(0, 4, 8) do squares(i).doCallback()
    assert(moves.size == 4 && moves.value == 4, s"${moves.size} lines, line ${moves.value} selected")
    assert(moves.text(4).contains("3. X 9"), moves.text(4).toString)
    moves.select(2); moves.doCallback() // back to move #1
    assert(labels == "X,,,,,,,,", labels)
    assert(moves.size == 4 && moves.value == 2, s"looking back changed the list: ${moves.size} lines, line ${moves.value}")
    assert(status.label == "Next: O", status.label)
    squares(1).doCallback() // a different second move: #2 and #3 are dropped
    assert(labels == "X,O,,,,,,,", labels)
    assert(moves.size == 3 && moves.text(3).contains("2. O 2"), s"${moves.size} lines")
    assert(step.Game().play(0).play(0).move == 1, "a taken square is refused")
