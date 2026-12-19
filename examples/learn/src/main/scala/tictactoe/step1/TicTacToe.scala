// Tic-tac-toe, step 1 of the scala-native-fltk tutorial (docs/manual/tutorial-tictactoe.md). CC0-1.0: copy freely.

package tictactoe.step1

import fltk.*

/** Step 1: a window with one button. */
object TicTacToe:
  def main(args: Array[String]): Unit =
    val window = Window(300, 300, "Tic-tac-toe")
    val square = Button(110, 110, 80, 80, "X")
    square.labelSize = 40
    window.end()

    window.show()
    App.run()
