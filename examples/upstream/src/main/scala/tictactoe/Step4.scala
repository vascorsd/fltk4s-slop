// Written for this repository's manual (docs/manual/tutorial-tictactoe.md). CC0-1.0 (LICENSE). See NOTICE.md.

package tictactoe

import fltk.*

/** Step 4: a status line; the game ends with a winner or a draw. */
object Step4 extends harness.Example:
  def source = harness.Source.tutorial("Tic-tac-toe, step 4: winning, drawing and a status line")

  private var squares = Vector.empty[Button] // test-only
  private var status: Frame = null          // test-only

  def run(): Unit =
    // ANCHOR: main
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
    this.squares = squares; this.status = status // test-only
    window.show()
    App.run()
    // ANCHOR_END: main

  override def selfTest(): Unit =
    assert(status.label == "Next: X", status.label)
    for i <- List(0, 3, 1, 4, 2) do squares(i).doCallback() // X takes the top row
    assert(status.label == "Winner: X", status.label)
    squares(8).doCallback() // the game is over: ignored
    assert(squares(8).label == "", "played after the end")
    assert(Board.winner(Vector(None, Some(Player.O), None, None, Some(Player.O), None, None, Some(Player.O), None))
             .contains(Player.O), "middle column")
