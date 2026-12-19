// Tic-tac-toe, step 3 of the scala-native-fltk tutorial (docs/manual/tutorial-tictactoe.md). CC0-1.0: copy freely.

package tictactoe.step3

import fltk.*

/** Step 3: the board lives in Scala; the buttons only show it. X and O take turns. */
object TicTacToe:
  def main(args: Array[String]): Unit =
    val window = Window(300, 300, "Tic-tac-toe")
    val grid   = Grid(0, 0, 300, 300)
    grid.setLayout(rows = 3, cols = 3, margin = 10, gap = 5)
    val squares = Vector.tabulate(9) { i =>
      val square = Button()
      square.labelSize = 40
      grid.setWidget(square, i / 3, i % 3)
      square
    }
    grid.end()
    window.end()

    // The state: what is in each square and whose turn it is.
    var board: Board = Board.empty
    var next         = Player.X

    // Make the buttons show the state. Called after every change.
    def render(): Unit =
      for (square, cell) <- squares.zip(board) do
        square.label = cell.fold("")(_.toString)

    for (square, i) <- squares.zipWithIndex do
      square.setCallback { _ =>
        if board(i).isEmpty then // a full square ignores clicks
          board = board.updated(i, Some(next))
          next = next.other
          render()
      }

    render()
    window.show()
    App.run()
