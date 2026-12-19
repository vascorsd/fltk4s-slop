package learn.tictactoe

import fltk.*
import harness.Find
import _root_.tictactoe.{step1 => step}

/** Tic-tac-toe, step 1: a window with one button. */
object Step1 extends harness.Example:
  def source = harness.Source.tutorial("tictactoe/step1", "Tic-tac-toe, step 1: a window with one button")
  def run(): Unit = step.TicTacToe.main(Array.empty)


  override def selfTest(): Unit =
    val w = Find.window
    assert(w.childCount == 1, s"${w.childCount} children")
    assert(Find.all[Button].map(_.label) == List("X"), "the button")
