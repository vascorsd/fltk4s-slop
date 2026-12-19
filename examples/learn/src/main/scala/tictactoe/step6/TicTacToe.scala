// Tic-tac-toe, step 6 of the scala-native-fltk tutorial (docs/manual/tutorial-tictactoe.md). CC0-1.0: copy freely.

package tictactoe.step6

import fltk.*

/** Step 6: the whole game as one immutable value (Game), a list of moves,
  * and going back in time by clicking one.
  */
object TicTacToe:
  def main(args: Array[String]): Unit =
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
    window.show()
    App.run()
