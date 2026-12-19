package learn.tictactoe

import fltk.*
import harness.Find
import _root_.tictactoe.{step4 => step}

/** Tic-tac-toe, step 4: winning, drawing and a status line. */
object Step4 extends harness.Example:
  def source = harness.Source.tutorial("tictactoe/step4", "Tic-tac-toe, step 4: winning, drawing and a status line")
  def run(): Unit = step.TicTacToe.main(Array.empty)

  private def squares = Find.all[Button].take(9)
  private def labels  = squares.map(_.label).mkString(",")
  private def status  = Find.all[Frame].head

  override def selfTest(): Unit =
    assert(status.label == "Next: X", status.label)
    for i <- List(0, 3, 1, 4, 2) do squares(i).doCallback() // X takes the top row
    assert(status.label == "Winner: X", status.label)
    squares(8).doCallback() // the game is over: ignored
    assert(squares(8).label == "", "played after the end")
    import step.{Board, Player}
    val middle: Board = Vector(None, Some(Player.O), None, None, Some(Player.O), None, None, Some(Player.O), None)
    assert(Board.winner(middle).contains(Player.O), "middle column")
