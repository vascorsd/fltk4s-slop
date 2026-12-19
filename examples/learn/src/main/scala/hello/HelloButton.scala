// A first program from the scala-native-fltk manual (docs/manual/introduction.md). CC0-1.0: copy freely.

package hello

import fltk.*

/** A window with a text area and a button; clicking the button changes the text. */
object HelloButton:
  def main(args: Array[String]): Unit =
    val window = Window(100, 100, 400, 300, "Hello")
    val frame  = Frame(0, 0, 400, 200, "")
    val button = Button(160, 210, 80, 40, "Click me!")
    window.end()
    window.show()
    button.setCallback(_ => frame.label = "Hello World!")
    App.run()
