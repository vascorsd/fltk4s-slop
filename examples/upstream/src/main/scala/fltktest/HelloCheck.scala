package fltktest

import scala.util.Using

import fltk.*
import harness.Find

/** Checks [[Hello]] from outside: the label's font, size and type, and that
  * it's drawn black with a gray shadow.
  */
object HelloCheck extends harness.Example:
  def source = harness.Source.fltk("test/hello.cxx")
  def run(): Unit = _root_.fltktest.Hello.main(Array.empty)

  override def selfTest(): Unit =
    val box = Find.labelled[Frame]("Hello, World!")
    assert(box.labelSize == 36)
    assert(box.labelFont == Font.HelveticaBoldItalic && box.labelType == LabelType.Shadow)
    // the label is drawn twice: the text in black and its shadow (FL_SHADOW_LABEL,
    // dark gray) offset by 2 px, so both colors appear in the middle of the box
    Using.resource(ImageSurface(box.w, box.h)) { surf =>
      surf.draw(box)
      Using.resource(surf.image()) { img =>
        val px = img.toRgbData
        val colors = (for y <- 30 until 70; x <- 20 until 280 yield
          val i = (y * img.w + x) * 3
          (px(i) & 0xff, px(i + 1) & 0xff, px(i + 2) & 0xff)).toSet
        assert(colors.contains((0, 0, 0)), "no black text")
        assert(colors.exists((r, g, b) => r == g && g == b && r > 40 && r < 160), s"no gray shadow in $colors")
      }
    }
