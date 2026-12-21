// Calculator, step 2 of the scala-native-fltk tutorial (docs/manual/tutorial-calculator.md). CC0-1.0: copy freely.

package calculator.step2

import fltk.*

/** Step 2: every key, built from a list of rows and placed by a Grid. */
object Calculator:
  // The keys as they appear, four columns per row. A key written twice is
  // two columns wide. C clears, ± changes the sign.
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
    display.label = "0"
    grid.setWidget(display, 0 to 0, 0 to 3) // row 0, columns 0 to 3

    for (row, r) <- rows.zipWithIndex; key <- row.distinct do
      val button = Button()
      button.label = key.toString
      button.labelSize = 18
      // One callback per kind of key. Only digits and C do something yet.
      if key.isDigit then
        button.setCallback(_ => display.label = if display.label == "0" then key.toString else display.label + key)
      else if key == 'C' then
        button.setCallback(_ => display.label = "0")
      grid.setWidget(button, r + 1 to r + 1, row.indexOf(key) to row.lastIndexOf(key))
    grid.end()

    window.end()
    window.show()
    App.run()
