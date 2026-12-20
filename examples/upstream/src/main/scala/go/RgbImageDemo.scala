// Ported from go-fltk `examples/rgb_image/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/rgb_image/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/upstream/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package go

import scala.util.Using

import fltk.*

/** go-fltk examples/rgb_image/main.go (MIT, (c) 2021 Piotr Wieczorek): RGB
  * images from raw bytes and from gray, RGBA and CMYK pixel data (Go's
  * `image` package; converted by hand here). (Named RgbImageDemo:
  * `RgbImage` is the fltk type.)
  *
  * Deviation: the raw image is scaled after it is set, on the box's copy:
  * scaling first would make the copy resample (see `Widget.setImageScaled`).
  */
object RgbImageDemo extends harness.Example:
  def source = harness.Source.goFltk("examples/rgb_image/main.go")

  private var boxes: Seq[Frame] = Nil

  private def boxWith(x: Int, y: Int, img: RgbImage): Frame =
    val b = Frame(x, y, 100, 100)
    b.box = BoxType.FlatBox
    b.image = Some(img) // a copy
    img.close()
    b

  /** CMYK to RGB as Go's color.CMYK.RGBA does (8-bit). */
  def cmykToRgb(c: Int, m: Int, y: Int, k: Int): (Int, Int, Int) =
    val w = 255 - k
    ((255 - c) * w / 255, (255 - m) * w / 255, (255 - y) * w / 255)

  def run(): Unit =
    val win = Window(0, 0, 400, 300, "")

    // raw bytes; the Go example fills them x-major, so the image is transposed
    val data = new Array[Byte](100 * 100 * 3)
    var i    = 0
    for x <- 0 until 100; y <- 0 until 100 do
      data(i) = x.toByte; data(i + 1) = y.toByte; data(i + 2) = ((x + y) % 256).toByte
      i += 3
    val image = RgbImage(data, 100, 100, ColorDepth.Rgb8)
    val box1 = boxWith(0, 0, image)
    box1.image.foreach(_.scale(100, 100, proportional = true, canExpand = true))

    // gray
    val gray = Array.tabulate[Byte](100 * 100)(p => ((p % 100) + (p / 100)).toByte)
    val box2 = boxWith(0, 100, RgbImage(gray, 100, 100, ColorDepth.L8))

    // RGBA
    val rgba = new Array[Byte](100 * 100 * 4)
    for y <- 0 until 100; x <- 0 until 100 do
      val p = (y * 100 + x) * 4
      rgba(p) = x.toByte; rgba(p + 1) = y.toByte; rgba(p + 2) = (x + y).toByte; rgba(p + 3) = 255.toByte
    val box3 = boxWith(0, 200, RgbImage(rgba, 100, 100, ColorDepth.Rgba8))

    // CMYK, converted to RGB
    val cmyk = new Array[Byte](100 * 100 * 3)
    for y <- 0 until 100; x <- 0 until 100 do
      val (r, g, b) = cmykToRgb(x & 0xff, y & 0xff, (x + y) & 0xff, (100 + x - y) & 0xff)
      val p = (y * 100 + x) * 3
      cmyk(p) = r.toByte; cmyk(p + 1) = g.toByte; cmyk(p + 2) = b.toByte
    val box4 = boxWith(100, 0, RgbImage(cmyk, 100, 100, ColorDepth.Rgb8))

    boxes = Seq(box1, box2, box3, box4)
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    val depths = boxes.map(_.image.map(_.depth).getOrElse(-1))
    assert(depths == Seq(3, 1, 4, 3), s"depths $depths")
    // the gray image keeps its values: pixel (x, y) = x + y
    val g = boxes(1).image.get.toRgbData
    assert((g(10 * 100 + 20) & 0xff) == 30, s"gray(20, 10) = ${g(10 * 100 + 20) & 0xff}")
    // the transposed raw image: pixel (x=3, y=7) holds (7, 3, 10)
    val r = boxes(0).image.get.toRgbData
    val p = (7 * 100 + 3) * 3
    assert((r(p), r(p + 1), r(p + 2)) == (7.toByte, 3.toByte, 10.toByte), s"raw(3, 7) = ${(r(p), r(p + 1), r(p + 2))}")
