// Written for this repository's manual (docs/manual/tutorial-tictactoe.md). CC0-1.0 (LICENSE). See NOTICE.md.

package tictactoe

import fltk.*

/** Step 5: a "New game" button that asks before throwing away a game, and keys 1 to 9. */
object Step5 extends harness.Example:
  def source = harness.Source.tutorial("Tic-tac-toe, step 5: a new-game button, a question, keyboard keys")

  private var squares = Vector.empty[Button] // test-only
  private var status: Frame = null          // test-only
  private var newGame: Button = null        // test-only

  def run(): Unit =
    // ANCHOR: main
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
    this.squares = squares; this.status = status; this.newGame = newGame // test-only
    window.show()
    App.run()
    // ANCHOR_END: main

  override def selfTest(): Unit =
    for i <- List(4, 0, 2, 6, 3, 5, 1, 7, 8) do squares(i).doCallback()
    assert(status.label == "Draw", status.label)
    newGame.doCallback() // the game is over: no question
    assert(squares.forall(_.label == "") && status.label == "Next: X", "new game")
    assert(squares(0).shortcut == Shortcut('1') && squares(8).shortcut == Shortcut('9'), "shortcuts")
