// Written for this repository's manual (docs/manual/tutorial-tictactoe.md). CC0-1.0 (LICENSE). See NOTICE.md.

package tictactoe

import fltk.*

/** Step 3: the board lives in Scala; the buttons only show it. X and O take turns. */
object Step3 extends harness.Example:
  def source = harness.Source.tutorial("Tic-tac-toe, step 3: the board as data, taking turns")

  private var squares = Vector.empty[Button] // test-only

  def run(): Unit =
    // ANCHOR: main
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
    this.squares = squares // test-only
    window.show()
    App.run()
    // ANCHOR_END: main

  override def selfTest(): Unit =
    def labels = squares.map(_.label).mkString(",")
    squares(0).doCallback(); squares(4).doCallback()
    assert(labels == "X,,,,O,,,,", labels)
    squares(4).doCallback() // taken: nothing happens, still X's turn
    squares(8).doCallback()
    assert(labels == "X,,,,O,,,,X", labels)
