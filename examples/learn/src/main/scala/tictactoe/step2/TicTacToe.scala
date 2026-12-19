// Tic-tac-toe, step 2 of the scala-native-fltk tutorial (docs/manual/tutorial-tictactoe.md). CC0-1.0: copy freely.

package tictactoe.step2

import fltk.*

/** Step 2: nine squares in a grid; clicking one writes X in it. */
object TicTacToe:
  def main(args: Array[String]): Unit =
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

    window.show()
    App.run()
