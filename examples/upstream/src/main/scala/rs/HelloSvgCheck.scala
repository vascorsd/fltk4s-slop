package rs

import scala.util.Using

import fltk.*
import harness.Find

/** Checks [[HelloSvg]] from outside: the label image is the SVG scaled to
  * fit 200x200; an SVG from a string parses and rasterizes, a bad one fails.
  */
object HelloSvgCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/hello_svg.rs")
  def run(): Unit = _root_.rs.HelloSvg.main(Array.empty)

  // the program's window icon
  private val Image2 = """<svg viewBox="0 0 100 100">
<circle fill="red" cx="50" cy="50" r="20"></circle>
</svg>"""

  override def selfTest(): Unit =
    val frame = Find.all[Frame].head
    val img   = frame.image.getOrElse(throw AssertionError("frame has no image"))
    assert(math.max(img.w, img.h) == 200, s"image is ${img.w}x${img.h}, expected to fit 200x200")
    assert(img.isInstanceOf[SvgImage], s"image is $img")
    // the from-string SVG parses and rasterizes
    Using.resource(SvgImage.fromData(Image2)) { s =>
      s.normalize()
      assert(s.w == 100 && s.h == 100 && s.depth == 4, s"string SVG is ${s.w}x${s.h}x${s.depth}")
    }
    // a bad document is an exception, not a crash
    val bad = scala.util.Try(SvgImage.fromData("not svg"))
    assert(bad.isFailure, "bad SVG loaded")
