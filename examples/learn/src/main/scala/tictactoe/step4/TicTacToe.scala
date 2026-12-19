// Tic-tac-toe, step 4 of the scala-native-fltk tutorial (docs/manual/tutorial-tictactoe.md). CC0-1.0: copy freely.

package tictactoe.step4

import fltk.*

/** Step 4: a status line; the game ends with a winner or a draw. */
object TicTacToe:
  def main(args: Array[String]): Unit =
    val window = Window(300, 340, "Tic-tac-toe")
    val grid   = Grid(0, 0, 300, 300)
    grid.setLayout(rows = 3, cols = 3, margin = 10, gap = 5)
    val squares = Vector.tabulate(9) { i =>
      val square = Button()
      square.labelSize = 40
      grid.setWidget(square, i / 3, i % 3)
      square
    }
    grid.end()
    val status = Frame(10, 300, 280, 30)
    status.labelSize = 18
    window.end()

    var board: Board = Board.empty
    var next         = Player.X

    def render(): Unit =
      for (square, cell) <- squares.zip(board) do square.label = cell.fold("")(_.toString)
      // The status is computed from the board each time, never stored.
      status.label = Board.winner(board) match
        case Some(p)                   => s"Winner: $p"
        case None if Board.full(board) => "Draw"
        case None                      => s"Next: $next"

    for (square, i) <- squares.zipWithIndex do
      square.setCallback { _ =>
        val over = Board.winner(board).isDefined || Board.full(board)
        if !over && board(i).isEmpty then
          board = board.updated(i, Some(next))
          next = next.other
          render()
      }

    render()
    window.show()
    App.run()
