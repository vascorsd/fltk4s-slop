package learn.tictactoe

import fltk.*
import harness.Find
import _root_.tictactoe.{step2 => step}

/** Tic-tac-toe, step 2: nine squares that react to clicks. */
object Step2 extends harness.Example:
  def source = harness.Source.tutorial("tictactoe/step2", "Tic-tac-toe, step 2: nine squares that react to clicks")
  def run(): Unit = step.TicTacToe.main(Array.empty)


  override def selfTest(): Unit =
    val sq = Find.all[Button]
    assert(sq.size == 9 && sq.forall(_.label == ""), "nine empty squares")
    sq(4).doCallback()
    assert(sq.map(_.label) == List("", "", "", "", "X", "", "", "", ""), sq.map(_.label).toString)
    assert(sq(2).x > sq(0).x && sq(6).y > sq(0).y, "laid out in rows and columns")
