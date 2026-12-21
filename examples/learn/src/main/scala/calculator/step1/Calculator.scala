// Calculator, step 1 of the scala-native-fltk tutorial (docs/manual/tutorial-calculator.md). CC0-1.0: copy freely.

package calculator.step1

import fltk.*

/** Step 1: a display and one key. */
object Calculator:
  def main(args: Array[String]): Unit =
    val window = Window(240, 320, "Calculator")

    // The display: a sunken white box whose label is the number, on the right.
    val display = Frame(10, 10, 220, 50, "0")
    display.box = BoxType.DownBox
    display.color = Color.White
    display.labelSize = 24
    display.align = Align.Right | Align.Inside

    val seven = Button(10, 70, 50, 50, "7")
    seven.labelSize = 18
    seven.setCallback { _ =>
      display.label = if display.label == "0" then "7" else display.label + "7"
    }

    window.end()
    window.show()
    App.run()
