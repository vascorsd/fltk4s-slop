// Written for this repository's manual (docs/manual/tutorial-tictactoe.md). CC0-1.0 (LICENSE). See NOTICE.md.

package tictactoe

import fltk.*

/** Step 2: nine squares in a grid; clicking one writes X in it. */
object Step2 extends harness.Example:
  def source = harness.Source.tutorial("Tic-tac-toe, step 2: nine squares that react to clicks")

  private var squares = Vector.empty[Button] // test-only

  def run(): Unit =
    // ANCHOR: main
    val window = Window(300, 300, "Tic-tac-toe")
    val grid   = Grid(0, 0, 300, 300)
    grid.setLayout(rows = 3, cols = 3, margin = 10, gap = 5)

    val squares = Vector.tabulate(9) { i =>
      val square = Button()
      square.labelSize = 40
      grid.setWidget(square, i / 3, i % 3) // row, column
      square.setCallback { b => b.label = "X" }
      square
    }
    grid.end()
    window.end()

    this.squares = squares // test-only
    window.show()
    App.run()
    // ANCHOR_END: main

  override def selfTest(): Unit =
    assert(squares.forall(_.label == ""), "empty at the start")
    squares(4).doCallback()
    assert(squares.map(_.label) == Vector("", "", "", "", "X", "", "", "", ""), squares.map(_.label).toString)
    assert(squares(2).x > squares(0).x && squares(6).y > squares(0).y, "laid out in rows and columns")
