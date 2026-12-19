// Written for this repository's manual (docs/manual/tutorial-tictactoe.md). CC0-1.0 (LICENSE). See NOTICE.md.

package tictactoe

import fltk.*

/** Step 1: a window with one button. */
object Step1 extends harness.Example:
  def source = harness.Source.tutorial("Tic-tac-toe, step 1: a window with one button")

  private var window: Window = null // test-only

  def run(): Unit =
    // ANCHOR: main
    val window = Window(300, 300, "Tic-tac-toe")
    val square = Button(110, 110, 80, 80, "X")
    square.labelSize = 40
    window.end()

    this.window = window // test-only
    window.show()
    App.run()
    // ANCHOR_END: main

  override def selfTest(): Unit =
    assert(window.childCount == 1, s"${window.childCount} children")
    assert(window.child(0).exists(_.label == "X"), "the button")
