package learn.recipes

import fltk.*
import harness.Find

/** Text that fits: short text gets the largest size, longer text a size at
  * which it fits and one point more doesn't, very long text the smallest.
  */
object FitText extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/FitText.scala",
    "I want text that always fits its box: measure it before drawing",
  )
  def run(): Unit = _root_.recipes.FitText.main(Array.empty)

  import _root_.recipes.FitText.fittingSize

  private def size = Find.all[Frame].last.label.stripPrefix("Font size ").toInt

  override def selfTest(): Unit =
    val box   = Find.all[Frame].head
    val input = Find.all[Input].head
    assert(size == 48 && box.label == "Hello", s"Hello: size $size")
    Find.enter(input, "x" * 300)
    assert(size == 8, s"300 characters: size $size")
    val text = "The quick brown fox jumps over the lazy dog"
    Find.enter(input, text)
    assert(size > 8 && size < 48 && box.labelSize == size, s"a sentence: size $size")
    def fits(s: Int) = { Draw.setFont(box.labelFont, s); val (w, h) = Draw.measure(text); w <= box.w - 16 && h <= box.h - 8 }
    assert(fits(size) && !fits(size + 1), s"size $size isn't the largest that fits")
    assert(fittingSize(text, box.labelFont, box.w - 16, box.h - 8) == size, "fittingSize")
