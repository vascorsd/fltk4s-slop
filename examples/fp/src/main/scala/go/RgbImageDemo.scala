// Ported from go-fltk `examples/rgb_image/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/rgb_image/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/upstream/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/go/RgbImageDemo.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package go

import cats.effect.{IO, Resource}
import cats.syntax.all.*

import fltk.effect.*
import fltk.{ColorDepth, RgbImage}

/** go-fltk examples/rgb_image/main.go (MIT, (c) 2021 Piotr Wieczorek): RGB
  * images from raw bytes and from gray, RGBA and CMYK pixel data. The pixel
  * data is computed by pure functions; each box is a resource.
  *
  * Deviation: the raw image is scaled after it is set, on the box's copy:
  * scaling first would make the copy resample (see `Widget.setImageScaled`).
  */
object RgbImageDemo extends harness.FpExample:
  def name    = "go/rgb_image_demo"
  def mirrors = Some("examples/upstream/src/main/scala/go/RgbImageDemo.scala")

  /** CMYK to RGB as Go's color.CMYK.RGBA does (8-bit). */
  def cmykToRgb(c: Int, m: Int, y: Int, k: Int): (Int, Int, Int) =
    val w = 255 - k
    ((255 - c) * w / 255, (255 - m) * w / 255, (255 - y) * w / 255)

  // raw bytes; the Go example fills them x-major, so the image is transposed
  def raw: Array[Byte] =
    (for x <- 0 until 100; y <- 0 until 100 yield Seq(x.toByte, y.toByte, ((x + y) % 256).toByte)).flatten.toArray
  def gray: Array[Byte] = Array.tabulate[Byte](100 * 100)(p => ((p % 100) + (p / 100)).toByte)
  def rgba: Array[Byte] =
    (for y <- 0 until 100; x <- 0 until 100 yield Seq(x.toByte, y.toByte, (x + y).toByte, 255.toByte)).flatten.toArray
  def cmyk: Array[Byte] =
    (for y <- 0 until 100; x <- 0 until 100 yield
      val (r, g, b) = cmykToRgb(x & 0xff, y & 0xff, (x + y) & 0xff, (100 + x - y) & 0xff)
      Seq(r.toByte, g.toByte, b.toByte)).flatten.toArray

  final case class Ui(win: Window, boxes: Seq[Frame])

  def ui(gui: Gui): Resource[IO, Ui] =
    // the box keeps a copy of the image
    def boxWith(win: Window, x: Int, y: Int, scale: Boolean = false)(img: => RgbImage): Resource[IO, Frame] =
      win.child {
        val b = fltk.Frame(x, y, 100, 100)
        b.box = BoxType.FlatBox
        val i = img
        b.image = Some(i)
        i.close()
        if scale then b.image.foreach(_.scale(100, 100, proportional = true, canExpand = true))
        b
      }
    for
      win   <- gui.window(fltk.Window(0, 0, 400, 300, ""))
      boxes <- List(
                 boxWith(win, 0, 0, scale = true)(RgbImage(raw, 100, 100, ColorDepth.Rgb8)),
                 boxWith(win, 0, 100)(RgbImage(gray, 100, 100, ColorDepth.L8)),
                 boxWith(win, 0, 200)(RgbImage(rgba, 100, 100, ColorDepth.Rgba8)),
                 boxWith(win, 100, 0)(RgbImage(cmyk, 100, 100, ColorDepth.Rgb8))
               ).sequence
      _     <- Resource.eval(win.show)
    yield Ui(win, boxes)

  def awaitDone(ui: Ui): IO[Unit] = ui.win.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    gui.exec {
      val boxes  = ui.boxes.map(_.core)
      val depths = boxes.map(_.image.map(_.depth).getOrElse(-1))
      assert(depths == Seq(3, 1, 4, 3), s"depths $depths")
      // the gray image keeps its values: pixel (x, y) = x + y
      val g = boxes(1).image.get.toRgbData
      assert((g(10 * 100 + 20) & 0xff) == 30, s"gray(20, 10) = ${g(10 * 100 + 20) & 0xff}")
      // the transposed raw image: pixel (x=3, y=7) holds (7, 3, 10)
      val r = boxes(0).image.get.toRgbData
      val p = (7 * 100 + 3) * 3
      assert((r(p), r(p + 1), r(p + 2)) == (7.toByte, 3.toByte, 10.toByte), s"raw(3, 7) = ${(r(p), r(p + 1), r(p + 2))}")
    }
