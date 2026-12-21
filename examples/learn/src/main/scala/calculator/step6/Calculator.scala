// Calculator, step 6 of the scala-native-fltk tutorial (docs/manual/tutorial-calculator.md). CC0-1.0: copy freely.

package calculator.step6

import fltk.*

/** Step 6: a dark theme, with flat rounded keys coloured by kind. */
object Calculator:
  val rows = List("CC±÷", "789×", "456−", "123+", "00.=")

  /** The calculator key for a key press, if it is one: Enter, Escape and
    * Backspace by the key, the rest by the character it types.
    */
  def keyFor(key: Key, text: String): Option[Char] =
    if key == Key.Enter || key == Key.KPEnter then Some('=')
    else if key == Key.Escape then Some('C')
    else if key == Key.BackSpace then Some('⌫')
    else text match
      case "*" => Some('×')
      case "/" => Some('÷')
      case "-" => Some('−')
      case t if t.length == 1 && "0123456789.+=".contains(t) => Some(t.head)
      case _   => None

  /** Digits, operators and the rest each get their own colour. */
  def colorOf(key: Char): Color =
    if key.isDigit || key == '.' then Color.fromHex(0x3b3f45)
    else if "÷×−+=".contains(key) then Color.fromHex(0x2a8c82)
    else Color.fromHex(0x5b616b)

  def main(args: Array[String]): Unit =
    // Theme colours are set before any widget is made. The background is
    // what windows and plain boxes are filled with, the foreground the
    // colour of labels.
    App.setBackground(0x1e, 0x20, 0x24)
    App.setForeground(0xf0, 0xf0, 0xf0)
    App.visibleFocus = false // no dotted box on the key last clicked

    val window = Window(240, 320, "Calculator")
    val grid   = Grid(0, 0, 240, 320)
    grid.setLayout(rows = 6, cols = 4, margin = 10, gap = 6)

    val display = Frame()
    display.box = BoxType.FlatBox // the window's own colour, no border
    display.labelSize = 32
    display.align = Align.Right | Align.Inside
    grid.setWidget(display, 0 to 0, 0 to 3)

    var calc = Calc()
    def press(key: Char): Unit =
      calc = calc.press(key)
      display.label = calc.display
    press('C')

    for (row, r) <- rows.zipWithIndex; key <- row.distinct do
      val button = Button()
      button.label = key.toString
      button.labelSize = 18
      button.box = BoxType.RFlatBox            // flat, with rounded corners
      button.color = colorOf(key)
      button.selectionColor = colorOf(key).lighter // while it is held down
      button.setCallback(_ => press(key))
      grid.setWidget(button, r + 1 to r + 1, row.indexOf(key) to row.lastIndexOf(key))
    grid.end()

    // Keys nobody else wants reach the window. Returning true means "used":
    // Escape then clears instead of closing the window.
    window.handle { (_, event) =>
      event == Event.KeyDown && keyFor(App.eventKey, App.eventText).exists { key => press(key); true }
    }

    window.end()
    // The grid takes all the room the window gains; the Grid then shares it
    // among its rows and columns. Not smaller than 200 x 280.
    window.resizable(grid)
    window.sizeRange(200, 280)
    window.show()
    App.run()
