package learn.tictactoe

import fltk.*
import harness.Find
import _root_.tictactoe.{step3 => step}

/** Tic-tac-toe, step 3: the board as data, taking turns. */
object Step3 extends harness.Example:
  def source = harness.Source.tutorial("tictactoe/step3", "Tic-tac-toe, step 3: the board as data, taking turns")
  def run(): Unit = step.TicTacToe.main(Array.empty)

  private def squares = Find.all[Button].take(9)
  private def labels  = squares.map(_.label).mkString(",")

  override def selfTest(): Unit =
    squares(0).doCallback(); squares(4).doCallback()
    assert(labels == "X,,,,O,,,,", labels)
    squares(4).doCallback() // taken: nothing happens, still X's turn
    squares(8).doCallback()
    assert(labels == "X,,,,O,,,,X", labels)
