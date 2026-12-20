// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** Fields for numbers: a spinner with up/down arrows, text fields that take
  * only whole numbers (IntInput) or decimals (FloatInput), and a slider that
  * shows its value. A summary line follows every change.
  */
object NumberFields:
  def main(args: Array[String]): Unit =
    val window  = Window(380, 240, "Print")
    val copies  = Spinner(120, 20, 70, 30, "Copies")
    val from    = IntInput(120, 60, 60, 30, "Pages")
    val to      = IntInput(210, 60, 60, 30, "to")
    val margin  = FloatInput(120, 100, 70, 30, "Margin (cm)")
    val scale   = HorValueSlider(120, 140, 240, 30, "Scale (%)")
    val summary = Frame(20, 185, 340, 40)
    window.end()

    copies.setRange(1, 99)
    copies.step = 1
    copies.value = 1
    from.value = "1"
    to.value = "10"
    margin.value = "2.5"
    scale.align = Align.Left // sliders put their label below by default
    scale.setRange(25, 200)
    scale.setStep(5)          // values are multiples of 5
    scale.value = 100

    def update(): Unit =
      summary.label = (from.value.toIntOption, to.value.toIntOption, margin.value.toDoubleOption) match
        case (Some(first), Some(last), Some(cm)) if 1 <= first && first <= last && cm >= 0 =>
          val sheets = (last - first + 1) * copies.value.toInt
          s"$sheets sheets at ${scale.value.toInt}%, with ${margin.value} cm margins"
        case _ => "Check the pages and the margin."

    for f <- List[InputExt](from, to, margin) do f.when = CallbackTrigger.Changed // on every keystroke
    for w <- List[Widget](copies, from, to, margin, scale) do w.setCallback(_ => update())
    update()

    window.show()
    App.run()
