// Calculator, step 4 of the scala-native-fltk tutorial (docs/manual/tutorial-calculator.md). CC0-1.0: copy freely.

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
