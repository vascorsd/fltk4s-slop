// Tic-tac-toe, step 5 of the scala-native-fltk tutorial (docs/manual/tutorial-tictactoe.md). CC0-1.0: copy freely.

package tictactoe.step5

import fltk.*

/** Step 5: a "New game" button that asks before throwing away a game, and keys 1 to 9. */
object TicTacToe:
  def main(args: Array[String]): Unit =
    val window = Window(300, 340, "Tic-tac-toe")
    val grid   = Grid(0, 0, 300, 300)
    grid.setLayout(rows = 3, cols = 3, margin = 10, gap = 5)
    val squares = Vector.tabulate(9) { i =>
      val square = Button()
      square.labelSize = 40
      square.shortcut = Shortcut(('1' + i).toChar) // keys 1 to 9, in reading order
      grid.setWidget(square, i / 3, i % 3)
      square
    }
    grid.end()
    val status  = Frame(10, 300, 170, 30)
    status.labelSize = 18
    status.align = Align.Left | Align.Inside
    val newGame = Button(190, 302, 100, 28, "New game")
    window.end()

    var board: Board = Board.empty
    var next         = Player.X

    def over       = Board.winner(board).isDefined || Board.full(board)
    def inProgress = board.exists(_.isDefined) && !over

    def render(): Unit =
      for (square, cell) <- squares.zip(board) do square.label = cell.fold("")(_.toString)
      status.label = Board.winner(board) match
        case Some(p)                   => s"Winner: $p"
        case None if Board.full(board) => "Draw"
        case None                      => s"Next: $next"

    for (square, i) <- squares.zipWithIndex do
      square.setCallback { _ =>
        if !over && board(i).isEmpty then
          board = board.updated(i, Some(next))
          next = next.other
          render()
      }

    newGame.setCallback { _ =>
      // Dialog.choice waits for an answer (the window stays responsive) and
      // returns the number of the button pressed.
      val sure = !inProgress ||
        Dialog.choice("This game isn't finished. Start a new one?", "Keep playing", "New game") == 1
      if sure then
        board = Board.empty
        next = Player.X
        render()
    }

    render()
    window.show()
    App.run()
