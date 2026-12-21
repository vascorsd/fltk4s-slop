// Calculator, step 3 of the scala-native-fltk tutorial (docs/manual/tutorial-calculator.md). CC0-1.0: copy freely.

package calculator.step3

import fltk.*

/** Step 3: the arithmetic moves into Calc; every key does the same thing. */
object Calculator:
  val rows = List("CC±÷", "789×", "456−", "123+", "00.=")

  def main(args: Array[String]): Unit =
    val window = Window(240, 320, "Calculator")
    val grid   = Grid(0, 0, 240, 320)
    grid.setLayout(rows = 6, cols = 4, margin = 10, gap = 6)

    val display = Frame()
    display.box = BoxType.DownBox
    display.color = Color.White
    display.labelSize = 24
    display.align = Align.Right | Align.Inside
    grid.setWidget(display, 0 to 0, 0 to 3)

    var calc = Calc()
    display.label = calc.display

    for (row, r) <- rows.zipWithIndex; key <- row.distinct do
      val button = Button()
      button.label = key.toString
      button.labelSize = 18
      button.setCallback { _ =>
        calc = calc.press(key)
        display.label = calc.display
      }
      grid.setWidget(button, r + 1 to r + 1, row.indexOf(key) to row.lastIndexOf(key))
    grid.end()

    window.end()
    window.show()
    App.run()
