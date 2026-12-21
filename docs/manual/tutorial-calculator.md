# A calculator, step by step

This chapter builds a pocket calculator in six steps: a display and one key, then every key, then
arithmetic that lives outside the GUI, the keyboard, resizing and a dark theme. Each step is a whole
program that runs on its own. It follows [Tic-tac-toe](tutorial-tictactoe.md) but doesn't need it.

Each step is a directory in `examples/learn/src/main/scala/calculator/` (`step1` to `step6`) with
one or two files and nothing else. Copy a directory into your own project and it compiles with
fltk-core alone. Run a step with

```sh
examples/learn/run.sh calculator.step1.Calculator
```

The code below is copied from those files by `tools/gen-book.py`, which refuses to build the manual
if the two differ. Each step is checked by `examples/upstream/smoke.sh learn/calculator`, which
clicks its keys and reads the display. A finished calculator, in one file, is also a
[recipe](recipes.md); the ports `rs/calculator` and `rs/calculator2` are fltk-rs's two.

## Step 1: a display and one key

<!-- snippet: ../../examples/learn/src/main/scala/calculator/step1/Calculator.scala -->
```scala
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
```

![Step 1](../screenshots/learn_calculator_step1.png)

- **The display is a `Frame`**, a box with a label and nothing else. `BoxType.DownBox` draws it
  sunken, `Align.Right | Align.Inside` puts the label at the right end, inside the box. Its label
  *is* the number for now.
- **The key's callback** runs when the button is clicked. It reads the label and writes it back
  longer. A "0" alone is replaced rather than extended, so the display never shows "07".
- Positions are in pixels from the window's top-left corner. Placing eighteen keys like this would
  be tedious, which is the next step.

## Step 2: every key, placed by a Grid

<!-- snippet: ../../examples/learn/src/main/scala/calculator/step2/Calculator.scala -->
```scala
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
```

![Step 2](../screenshots/learn_calculator_step2.png)

- **The keys are data.** `rows` lists them as they look, four columns per row. The loop makes one
  button per distinct character. A key written twice (`"CC"`, `"00"`) spans from its first column
  to its last: `row.indexOf(key) to row.lastIndexOf(key)`.
- **`Grid`** places its children in cells: `setLayout` gives the number of rows and columns, the
  margin around them and the gap between them, and `setWidget(widget, rows, columns)` puts a widget
  in a cell or across a range of them. Widgets made inside it need no coordinates.
- **One callback per kind of key.** Digits append, C clears, the rest do nothing yet. To make
  `+` work, the program needs to remember the first number and the operator while you type the
  second, and a label is a poor place for that.

## Step 3: the arithmetic in a plain model

<!-- snippet: ../../examples/learn/src/main/scala/calculator/step3/Calc.scala -->
```scala
package calculator.step3

import java.math.MathContext

/** What the calculator remembers, as plain data: the number shown, the
  * number and operator waiting for a second number, and whether the next
  * digit starts a new number. No widgets here, so it can be tried on its own:
  * `"12+3=".foldLeft(Calc())(_.press(_)).display` is "15".
  */
final case class Calc(display: String = "0", pending: Option[(BigDecimal, Char)] = None, fresh: Boolean = true):
  def press(key: Char): Calc = key match
    case d if d.isDigit =>
      copy(display = if fresh || display == "0" then d.toString else display + d, fresh = false)
    case '.' =>
      if fresh then copy(display = "0.", fresh = false)
      else if display.contains('.') then this
      else copy(display = display + ".")
    case 'C' => Calc()
    case '±' =>
      if display == "0" || display == "Error" then this
      else copy(display = if display.startsWith("-") then display.drop(1) else "-" + display)
    case '=' => Calc(result)
    case op  => Calc(result, Calc.number(result).map(n => (n, op))) // + − × ÷

  // The waiting operation applied to the number shown, or just that number.
  private def result: String = pending match
    case Some((left, op)) if !fresh => Calc.compute(left, op, Calc.number(display).getOrElse(0))
    case _                          => display

object Calc:
  def number(s: String): Option[BigDecimal] = scala.util.Try(BigDecimal(s)).toOption

  def compute(left: BigDecimal, op: Char, right: BigDecimal): String = op match
    case '+' => show(left + right)
    case '−' => show(left - right)
    case '×' => show(left * right)
    case '÷' => if right == 0 then "Error" else show(left / right)
    case _   => show(right)

  // 16 significant digits, no trailing zeros: 1/3 is 0.3333333333333333, 0.1+0.2 is 0.3.
  def show(n: BigDecimal): String = n.round(MathContext.DECIMAL64).bigDecimal.stripTrailingZeros.toPlainString
```

<!-- snippet: ../../examples/learn/src/main/scala/calculator/step3/Calculator.scala -->
```scala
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
```

![Step 3](../screenshots/learn_calculator_step3.png)

- **`Calc` knows nothing about widgets.** It's an immutable value; `press` returns the next one.
  So it can be tried without a window, and this step's check runs it through sixteen key sequences
  (`"0.1+0.2="` is `"0.3"`, `"5÷0="` is `"Error"`) before it clicks anything.
- **What it remembers**: the number shown, the *pending* number and operator, and `fresh`: whether
  the next digit starts a new number (after an operator or `=`). Pressing an operator when a second
  number was typed first finishes the pending operation, as pocket calculators do: `2+3×4=` is 20.
- **`BigDecimal`**, not `Double`: 0.1 + 0.2 is exactly 0.3. Results are rounded to 16 significant
  digits, so 1 ÷ 3 ends.
- **The GUI got simpler**: every key does the same thing, `calc = calc.press(key)`, then shows
  `calc.display`. The state lives in one `var`, changed in one place.

## Step 4: the keyboard

<!-- snippet: ../../examples/learn/src/main/scala/calculator/step4/Calculator.scala -->
```scala
package calculator.step4

import fltk.*

/** Step 4: the keyboard works too. */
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
    def press(key: Char): Unit =
      calc = calc.press(key)
      display.label = calc.display
    press('C')

    for (row, r) <- rows.zipWithIndex; key <- row.distinct do
      val button = Button()
      button.label = key.toString
      button.labelSize = 18
      button.setCallback(_ => press(key))
      grid.setWidget(button, r + 1 to r + 1, row.indexOf(key) to row.lastIndexOf(key))
    grid.end()

    // Keys nobody else wants reach the window. Returning true means "used":
    // Escape then clears instead of closing the window.
    window.handle { (_, event) =>
      event == Event.KeyDown && keyFor(App.eventKey, App.eventText).exists { key => press(key); true }
    }

    window.end()
    window.show()
    App.run()
```

`Calc` gains one key, `⌫` (Backspace), which removes the last character typed:

<!-- snippet: ../../examples/learn/src/main/scala/calculator/step4/Calc.scala -->
```scala
package calculator.step4

import java.math.MathContext

/** What the calculator remembers, as plain data: the number shown, the
  * number and operator waiting for a second number, and whether the next
  * digit starts a new number. No widgets here, so it can be tried on its own:
  * `"12+3=".foldLeft(Calc())(_.press(_)).display` is "15".
  */
final case class Calc(display: String = "0", pending: Option[(BigDecimal, Char)] = None, fresh: Boolean = true):
  def press(key: Char): Calc = key match
    case d if d.isDigit =>
      copy(display = if fresh || display == "0" then d.toString else display + d, fresh = false)
    case '.' =>
      if fresh then copy(display = "0.", fresh = false)
      else if display.contains('.') then this
      else copy(display = display + ".")
    case 'C' => Calc()
    case '⌫' => // Backspace: forget the last character typed
      if fresh then this
      else copy(display = display.dropRight(1) match { case "" | "-" => "0"; case rest => rest })
    case '±' =>
      if display == "0" || display == "Error" then this
      else copy(display = if display.startsWith("-") then display.drop(1) else "-" + display)
    case '=' => Calc(result)
    case op  => Calc(result, Calc.number(result).map(n => (n, op))) // + − × ÷

  // The waiting operation applied to the number shown, or just that number.
  private def result: String = pending match
    case Some((left, op)) if !fresh => Calc.compute(left, op, Calc.number(display).getOrElse(0))
    case _                          => display

object Calc:
  def number(s: String): Option[BigDecimal] = scala.util.Try(BigDecimal(s)).toOption

  def compute(left: BigDecimal, op: Char, right: BigDecimal): String = op match
    case '+' => show(left + right)
    case '−' => show(left - right)
    case '×' => show(left * right)
    case '÷' => if right == 0 then "Error" else show(left / right)
    case _   => show(right)

  // 16 significant digits, no trailing zeros: 1/3 is 0.3333333333333333, 0.1+0.2 is 0.3.
  def show(n: BigDecimal): String = n.round(MathContext.DECIMAL64).bigDecimal.stripTrailingZeros.toPlainString
```

- **Where keys go.** FLTK gives a key press (`Event.KeyDown`) to the widget with the keyboard focus,
  then to its parents, up to the window, until one of them returns true
  ([Fl.cxx](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/src/Fl.cxx#L1531-L1537)). The buttons don't want digits, so they reach the window's
  `handle` hook.
- **`App.eventKey` and `App.eventText`.** The key says which key it was (`Key.Enter`,
  `Key.Escape`); the text says what it types, which depends on the keyboard layout and Shift: `*`
  is Shift-8 on many keyboards, so operators are recognised by their text.
- **`keyFor` is a plain function**, like `Calc`: the check tests it directly. A check can't type
  (cfltk has no way to set the event's key), so only the mapping is checked, not the typing.
- **Returning true** means "used". If nobody used Escape, FLTK would close the window
  ([Fl.cxx](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/src/Fl.cxx#L1568)); here it clears instead.

## Step 5: resizing

The same program; only the end of `main` changes:

<!-- snippet: ../../examples/learn/src/main/scala/calculator/step5/Calculator.scala -->
```scala
package calculator.step5

import fltk.*

/** Step 5: the window can be resized, and the keys grow with it. */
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
    def press(key: Char): Unit =
      calc = calc.press(key)
      display.label = calc.display
    press('C')

    for (row, r) <- rows.zipWithIndex; key <- row.distinct do
      val button = Button()
      button.label = key.toString
      button.labelSize = 18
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
```

![Step 5](../screenshots/learn_calculator_step5.png)

- **`resizable(grid)`** says which child takes the room a window gains or loses. Without it the
  window can't be resized at all. The grid then shares the room among its rows and columns, so the
  keys grow (the check makes the window 360 × 480 and measures key 7).
- **`sizeRange(200, 280)`** is the smallest size the user can drag the window to. A maximum can
  follow (`sizeRange(200, 280, 800, 1000)`); 0 means none.

## Step 6: a dark theme

<!-- snippet: ../../examples/learn/src/main/scala/calculator/step6/Calculator.scala -->
```scala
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
```

![Step 6](../screenshots/learn_calculator_step6.png)

- **Theme colours first.** `App.setBackground` changes FLTK's background grey everywhere (windows,
  buttons, boxes), `App.setForeground` the colour of labels. Set them before making widgets, or
  redraw everything after.
- **`BoxType.RFlatBox`** draws a flat box with rounded corners. A button shows its
  `selectionColor` while it's held down; a lighter shade of its own colour reads as "pressed".
- **`Color.fromHex(0x2a8c82)`** makes a colour from its RGB value. Keys are coloured by kind
  (`colorOf`), which the check reads back.
- **`App.visibleFocus = false`** hides the dotted focus box FLTK draws on the key last clicked:
  keys typed go to the window anyway. The [theme switcher recipe](recipes.md) changes themes while
  the program runs.

## Where to go next

- Add `%` and keyboard shortcuts on the buttons themselves (`button.shortcut = Shortcut('*')`):
  the [calculator recipe](recipes.md) does both.
- Keep a history of results in a `HoldBrowser` next to the keys, and click one to reuse it.
- Write it with the fp layer ([The fp layer](tutorial-fp.md)): `Calc` doesn't change.
