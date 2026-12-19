// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** A window with a button that counts its clicks. */
object ClickCounter:
  def main(args: Array[String]): Unit =
    val window = Window(300, 140, "A button")
    val status = Frame(20, 20, 260, 40, "Not clicked yet")
    val button = Button(100, 80, 100, 34, "Click me")
    window.end()

    var clicks = 0
    button.setCallback { _ =>
      clicks += 1
      status.label = s"Clicked $clicks time${if clicks == 1 then "" else "s"}"
    }

    window.show()
    App.run()
