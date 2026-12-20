// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** A feet and metres converter that works both ways: typing in either field
  * updates the other at once. Setting a field's value from code doesn't run
  * its callback, so the two fields don't keep updating each other.
  */
object FeetToMetres:
  def main(args: Array[String]): Unit =
    val metresPerFoot = 0.3048
    val window = Window(300, 120, "Feet and metres")
    val feet   = FloatInput(90, 20, 130, 30, "Feet")
    val metres = FloatInput(90, 65, 130, 30, "Metres")
    window.end()

    def show(v: Double): String = // at most 3 decimals, no trailing zeros
      BigDecimal(v).setScale(3, BigDecimal.RoundingMode.HALF_UP).bigDecimal.stripTrailingZeros.toPlainString

    def convert(from: FloatInput, to: FloatInput, factor: Double): Unit =
      from.value.toDoubleOption.filter(_.isFinite) match
        case Some(v)                   => to.value = show(v * factor)
        case None if from.value == ""  => to.value = ""
        case None                      => () // half typed, like "-" or "1e": leave the other alone

    for f <- List(feet, metres) do f.when = CallbackTrigger.Changed // on every keystroke
    feet.setCallback(_ => convert(feet, metres, metresPerFoot))
    metres.setCallback(_ => convert(metres, feet, 1 / metresPerFoot))

    window.show()
    App.run()
