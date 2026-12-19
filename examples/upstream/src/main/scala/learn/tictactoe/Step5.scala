package learn.tictactoe

import fltk.*
import harness.Find
import _root_.tictactoe.{step5 => step}

/** Tic-tac-toe, step 5: a new-game button, a question, keyboard keys. */
object Step5 extends harness.Example:
  def source = harness.Source.tutorial("tictactoe/step5", "Tic-tac-toe, step 5: a new-game button, a question, keyboard keys")
  def run(): Unit = step.TicTacToe.main(Array.empty)

  private def squares = Find.all[Button].take(9)
  private def labels  = squares.map(_.label).mkString(",")
  private def status  = Find.all[Frame].head

  override def selfTest(): Unit =
    for i <- List(4, 0, 2, 6, 3, 5, 1, 7, 8) do squares(i).doCallback()
    assert(status.label == "Draw", status.label)
    Find.labelled[Button]("New game").doCallback() // the game is over: no question
    assert(squares.forall(_.label == "") && status.label == "Next: X", "new game")
    assert(squares(0).shortcut == Shortcut('1') && squares(8).shortcut == Shortcut('9'), "shortcuts")
