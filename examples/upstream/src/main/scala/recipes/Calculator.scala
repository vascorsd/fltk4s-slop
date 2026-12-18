// Written for this repository's manual (docs/manual/recipes.md). CC0-1.0 (LICENSE). See NOTICE.md.

package recipes

import java.math.MathContext

import fltk.*

// ANCHOR: model
/** What a pocket calculator remembers: the number shown, the number before the
  * operator, the operator, and whether the next digit starts a new number.
  * Plain data: the widgets only show it.
  */
final case class Calc(display: String = "0", left: Option[BigDecimal] = None, op: Option[Char] = None,
                      fresh: Boolean = true):
  def press(key: Char): Calc = key match
    case d if d.isDigit => copy(display = if fresh || display == "0" then d.toString else display + d, fresh = false)
    case '.'            => if fresh then copy(display = "0.", fresh = false)
                           else if display.contains('.') then this else copy(display = display + ".")
    case 'c'            => Calc()
    case '±'            => copy(display = Calc.show(-value))
    case '%'            => copy(display = Calc.show(value / 100))
    case '='            => left.zip(op).fold(this) { (l, o) => Calc(Calc.compute(l, o, value)) }
    case o              => // + - × ÷: finish the pending operation first, as pocket calculators do
      val shown = left.zip(op).filterNot(_ => fresh).fold(display)((l, p) => Calc.compute(l, p, value))
      Calc(shown, Calc.parse(shown), Some(o))

  private def value: BigDecimal = Calc.parse(display).getOrElse(BigDecimal(0))

object Calc:
  def parse(s: String): Option[BigDecimal] = s.toDoubleOption.map(_ => BigDecimal(s))
  def show(v: BigDecimal): String =
    val s = v.round(MathContext.DECIMAL64).bigDecimal.stripTrailingZeros.toPlainString
    if s == "-0" then "0" else s
  def compute(l: BigDecimal, op: Char, r: BigDecimal): String = op match
    case '+' => show(l + r)
    case '-' => show(l - r)
    case '×' => show(l * r)
    case '÷' => if r == 0 then "Error" else show(l / r)
    case _   => show(r)
// ANCHOR_END: model

/** A four-function calculator: a [[Grid]] of buttons over a display, each
  * button with a keyboard shortcut, and the arithmetic in a separate, plain
  * model ([[Calc]]) that the self-test checks on its own.
  */
object Calculator extends harness.Example:
  def source = harness.Source.recipe(
    "I want a basic calculator",
    harness.Ref("TkDocs: the classic first GUI exercises", "https://tkdocs.com/tutorial/"),
  )

  private var keys    = Map.empty[Char, Button] // test-only
  private var display: Frame = null             // test-only

  def run(): Unit =
    // ANCHOR: ui
    val layout = List(
      "c±%÷",
      "789×",
      "456-",
      "123+",
      "0.=",
    )
    val window = Window(260, 330, "Calculator")
    val grid   = Grid(0, 0, 260, 330)
    grid.setLayout(rows = 6, cols = 4, margin = 10, gap = 6)

    val display = Frame()
    display.box = BoxType.DownBox
    display.color = Color.White
    display.labelSize = 28
    display.align = Align.Right | Align.Inside
    grid.setWidget(display, 0 to 0, 0 to 3) // row 0, columns 0 to 3

    var state = Calc()
    for (row, r) <- layout.zipWithIndex; (key, c) <- row.zipWithIndex do
      val button = Button()
      button.label = key match { case 'c' => "C"; case '-' => "−"; case other => other.toString }
      button.labelSize = 18
      button.shortcut = key match // the key that presses it
        case '×' => Shortcut('*')
        case '÷' => Shortcut('/')
        case '=' => Shortcut('=')
        case '±' => Shortcut.None
        case k   => Shortcut(k)
      button.setCallback { _ =>
        state = state.press(key)
        display.label = state.display
      }
      if key == '0' then grid.setWidget(button, r + 1 to r + 1, 0 to 1) // "0" is two columns wide
      else grid.setWidget(button, r + 1, if r == 4 then c + 1 else c)
      keys += key -> button // test-only
    grid.end()
    display.label = state.display

    window.end()
    window.resizable(grid)
    this.display = display // test-only
    window.show()
    App.run()
    // ANCHOR_END: ui

  override def selfTest(): Unit =
    def model(keys: String) = keys.foldLeft(Calc())(_.press(_)).display
    val cases = List("12+3=" -> "15", "7÷2=" -> "3.5", "0.1+0.2=" -> "0.3", "5÷0=" -> "Error",
                     "2+3×4=" -> "20", "9±" -> "-9", "50%" -> "0.5", "1..5" -> "1.5", "c" -> "0", "8-10=" -> "-2")
    for (in, want) <- cases do assert(model(in) == want, s"$in gave ${model(in)}, want $want")
    // The same through the buttons, as a user would click them.
    "12+3=".foreach(k => keys(k).doCallback())
    assert(display.label == "15", s"display '${display.label}'")
    keys('c').doCallback()
    assert(display.label == "0", s"display '${display.label}' after C")
    // Every key is on the grid, and the display spans the top row.
    assert(keys.size == 19, s"${keys.size} keys")
    assert(display.w > keys('c').w * 3, s"display ${display.w} wide")
