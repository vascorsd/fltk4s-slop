// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** Text that always fits its box: measure it, and pick the largest font
  * size (up to 48) at which it does. Draw.measure gives the size of a text
  * in the current font, as drawText would lay it out.
  */
object FitText:
  /** The largest size from 48 down to 8 at which `text` fits in w x h. */
  def fittingSize(text: String, font: Font, w: Int, h: Int): Int =
    (48 to 8 by -1).find { size =>
      Draw.setFont(font, size)
      val (tw, th) = Draw.measure(text)
      tw <= w && th <= h
    }.getOrElse(8)

  def main(args: Array[String]): Unit =
    val window = Window(360, 170, "Fit text")
    val text   = Input(10, 10, 340, 28)
    text.when = CallbackTrigger.Changed
    text.value = "Hello"
    val box = Frame(10, 50, 340, 80)
    box.box = BoxType.DownBox
    box.color = Color.White
    val sizeShown = Frame(10, 136, 340, 24)
    sizeShown.align = Align.Left | Align.Inside
    window.end()

    def fit(): Unit =
      val label = Labels.escape(text.value)
      val size  = fittingSize(label, box.labelFont, box.w - 16, box.h - 8)
      box.label = label
      box.labelSize = size
      sizeShown.label = s"Font size $size"
      window.redraw()

    text.setCallback(_ => fit())
    fit()
    window.show()
    App.run()
