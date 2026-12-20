package go

import fltk.*
import harness.Find

/** Checks [[RgbImageDemo]] from outside: the four boxes' images have the
  * expected depths, and the gray and the transposed raw image keep their
  * pixel values.
  */
object RgbImageDemoCheck extends harness.Example:
  def source = harness.Source.goFltk("examples/rgb_image/main.go")
  def run(): Unit = _root_.go.RgbImageDemo.main(Array.empty)

  override def selfTest(): Unit =
    val boxes  = Find.all[Frame] // in creation order: raw, gray, RGBA, CMYK
    val depths = boxes.map(_.image.map(_.depth).getOrElse(-1))
    assert(depths == Seq(3, 1, 4, 3), s"depths $depths")
    // the gray image keeps its values: pixel (x, y) = x + y
    val g = boxes(1).image.get.toRgbData
    assert((g(10 * 100 + 20) & 0xff) == 30, s"gray(20, 10) = ${g(10 * 100 + 20) & 0xff}")
    // the transposed raw image: pixel (x=3, y=7) holds (7, 3, 10)
    val r = boxes(0).image.get.toRgbData
    val p = (7 * 100 + 3) * 3
    assert((r(p), r(p + 1), r(p + 2)) == (7.toByte, 3.toByte, 10.toByte), s"raw(3, 7) = ${(r(p), r(p + 1), r(p + 2))}")
