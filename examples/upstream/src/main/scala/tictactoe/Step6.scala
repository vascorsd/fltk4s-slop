// Written for this repository's manual (docs/manual/tutorial-tictactoe.md). CC0-1.0 (LICENSE). See NOTICE.md.

package tictactoe

import fltk.*

/** Step 6: the whole game as one immutable value ([[Game]]), a list of moves,
  * and going back in time by clicking one.
  */
object Step6 extends harness.Example:
  def source = harness.Source.tutorial("Tic-tac-toe, step 6: history and going back in time")

  private var squares = Vector.empty[Button] // test-only
  private var status: Frame = null          // test-only
  private var moves: HoldBrowser = null     // test-only

  def run(): Unit =
    // ANCHOR: main
    val window = Window(460, 340, "Tic-tac-toe")
    val grid   = Grid(0, 0, 300, 300)
    grid.setLayout(rows = 3, cols = 3, margin = 10, gap = 5)
    val squares = Vector.tabulate(9) { i =>
      val square = Button()
      square.labelSize = 40
      square.shortcut = Shortcut(('1' + i).toChar)
      grid.setWidget(square, i / 3, i % 3)
      square
    }
    grid.end()
    val status = Frame(10, 300, 280, 30)
    status.labelSize = 18
    status.align = Align.Left | Align.Inside
    val moves = HoldBrowser(300, 10, 150, 320) // a list where one line is selected
    window.end()

    var game = Game()

    def render(): Unit =
      for (square, cell) <- squares.zip(game.board) do square.label = cell.fold("")(_.toString)
      status.label = game.status
      // One line per board in the history; lines are numbered from 1.
      while moves.size > game.history.size do moves.remove(moves.size)
      while moves.size < game.history.size do
        moves.add(if moves.size == 0 then "Game start" else s"Move #${moves.size}")
      moves.select(game.move + 1)

    for (square, i) <- squares.zipWithIndex do
      square.setCallback { _ => game = game.play(i); render() }

    moves.setCallback { m =>
      if m.value > 0 then // 0: a click below the last line selects nothing
        game = game.goTo(m.value - 1)
      render()
    }

    render()
    this.squares = squares; this.status = status; this.moves = moves // test-only
    window.show()
    App.run()
    // ANCHOR_END: main

  override def selfTest(): Unit =
    def labels = squares.map(_.label).mkString(",")
    for i <- List(0, 4, 8) do squares(i).doCallback()
    assert(moves.size == 4 && moves.value == 4, s"${moves.size} lines, line ${moves.value} selected")
    moves.select(2); moves.doCallback() // back to move #1
    assert(labels == "X,,,,,,,,", labels)
    assert(status.label == "Next: O", status.label)
    squares(1).doCallback() // a different second move: #2 and #3 are dropped
    assert(labels == "X,O,,,,,,,", labels)
    assert(moves.size == 3 && moves.text(3).contains("Move #2"), s"${moves.size} lines")
