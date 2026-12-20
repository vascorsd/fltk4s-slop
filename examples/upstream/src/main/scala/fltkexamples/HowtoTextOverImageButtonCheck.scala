package fltkexamples

import scala.util.Using

import fltk.*
import harness.Find

/** Checks [[HowtoTextOverImageButton]] from outside: both buttons have the
  * 135x20 gradient as a backdrop, drawn behind the label (light on the left,
  * darker on the right).
  */
object HowtoTextOverImageButtonCheck extends harness.Example:
  def source = harness.Source.fltk("examples/howto-text-over-image-button.cxx")
  def run(): Unit = _root_.fltkexamples.HowtoTextOverImageButton.main(Array.empty)

  override def selfTest(): Unit =
    for b <- Seq(Find.labelled[Button]("Button 1"), Find.labelled[Button]("Button 2")) do
      val img = b.image.getOrElse(throw AssertionError(s"${b.label} has no image"))
      assert(img.w == 135 && img.h == 20, s"${b.label}: image ${img.w}x${img.h}")
      assert(b.align.has(Align.ImageBackdrop), s"${b.label}: align ${b.align.code}")
      // drawn behind the label: light gray (#e0e0e0) on the left, darker (#909090) on the right
      Using.resource(ImageSurface(b.w, b.h)) { surf =>
        surf.draw(b)
        Using.resource(surf.image()) { shot =>
          val px = shot.toRgbData
          def gray(x: Int, y: Int) = px((y * b.w + x) * 3) & 0xff
          val (left, right) = (gray(8, 12), gray(132, 12))
          assert(left >= 0xc8 && left <= 0xe0 && right >= 0x90 && right < 0xa8, s"${b.label}: no gradient backdrop ($left -> $right)")
        }
      }
