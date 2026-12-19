// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import java.math.MathContext

import fltk.*

/** What a pocket calculator remembers: the number shown, the number before the
  * operator, the operator, whether the next digit starts a new number
  * (`fresh`), and whether a number was entered since the operator (`typed`).
  * Plain data: the widgets only show it.
  */
final case class Calc(display: String = "0", left: Option[BigDecimal] = None, op: Option[Char] = None,
                      fresh: Boolean = true, typed: Boolean = false):
  def press(key: Char): Calc = key match
    case d if d.isDigit =>
      val shown = if fresh || display == "0" then d.toString else if display == "-0" then s"-$d" else display + d
      copy(display = shown, fresh = false, typed = true)
    case '.' => if fresh then copy(display = "0.", fresh = false, typed = true)
                else if display.contains('.') then this else copy(display = display + ".")
    case 'c' => Calc()
    case '±' => // before a number is typed: start a negative one; otherwise negate what's shown
      if (op.isDefined && !typed) || (fresh && display == "0") then copy(display = "-0", fresh = false, typed = true)
      else copy(display = if display.startsWith("-") then display.tail else s"-$display")
    case '%' => copy(display = Calc.show(value / 100), fresh = true, typed = true)
    case '=' => left.zip(op).fold(this) { (l, o) => Calc(Calc.compute(l, o, value)) }
    case o   => // + - × ÷: finish the pending operation first, as pocket calculators do
      if display == "Error" then Calc().press(o)
      else
        val shown = left.zip(op).filter(_ => typed).fold(display)((l, p) => Calc.compute(l, p, value))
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

/** A four-function calculator: a Grid of buttons over a display, each button
  * with a keyboard shortcut, and the arithmetic in a separate, plain model
  * (Calc) that can be tested without a window.
  */
object Calculator:
  def main(args: Array[String]): Unit =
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
    grid.end()
    display.label = state.display

    window.end()
    window.resizable(grid)
    window.show()
    App.run()
