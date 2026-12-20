package rs

import scala.util.Using

import fltk.*
import harness.Find

/** Checks [[Rgb]] from outside: the conversion chain it uses keeps size and
  * gives the requested depth and the sRGB curve, and the frame draws what
  * that chain makes of the XOR pattern.
  */
object RgbCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/rgb.rs")
  def run(): Unit = _root_.rs.Rgb.main(Array.empty)

  /** The XOR pattern, RGBA: pixel (x, y) is the colour 0xRRGGBB = x ^ y. */
  private def pattern(w: Int, h: Int): Array[Byte] =
    val fb = new Array[Byte](w * h * 4)
    for i <- 0 until w * h do
      val (r, g, b) = Utils.hex2rgb((i % w) ^ (i / w))
      fb(i * 4) = r.toByte; fb(i * 4 + 1) = g.toByte; fb(i * 4 + 2) = b.toByte; fb(i * 4 + 3) = 255.toByte
    fb

  override def selfTest(): Unit =
    // the conversion chain keeps size and gives the requested depth
    Using.Manager { use =>
      val img = use(RgbImage(pattern(64, 32), 64, 32, ColorDepth.Rgba8))
      val out = use(use(use(img.toSrgbImage).blur(8)).convert(ColorDepth.Rgb8))
      assert(out.w == 64 && out.h == 32 && out.depth == 3, s"got ${out.w}x${out.h}x${out.depth}")
      val px = out.toRgbData
      assert(px.length == 64 * 32 * 3, s"${px.length} bytes")
      // the middle isn't blurred: pixel (32, 16) is hex2rgb(32 ^ 16) gamma-encoded,
      // and the sRGB curve takes 48 to 255 * (1.055 * (48 / 255)^(1 / 2.4) - 0.055) = 120.1
      val (r, g, b) = Utils.hex2rgb(32 ^ 16)
      assert(r == 0 && g == 0 && b == 48, s"hex2rgb gave ($r, $g, $b)")
      val i = (16 * 64 + 32) * 3
      assert(px(i) == 0 && px(i + 1) == 0 && (px(i + 2) & 0xff) == 120, s"pixel is ${px.slice(i, i + 3).map(_ & 0xff).toList}")
    }.get

    // the frame, drawn into an image, against the same chain at its size
    val frame = Find.all[Frame].head
    val (w, h) = (frame.w, frame.h)
    Using.Manager { use =>
      val want = use(use(use(use(RgbImage(pattern(w, h), w, h, ColorDepth.Rgba8)).toSrgbImage).blur(50)).convert(ColorDepth.Rgb8)).toRgbData
      val surf = use(ImageSurface(w, h))
      surf.draw(frame)
      val got = use(surf.image())
      assert(got.dataW == w && got.dataH == h, s"drawn ${got.dataW}x${got.dataH}, frame ${w}x$h")
      val gpx = got.toRgbData
      for (x, y) <- Seq((w / 2, h / 2), (10, 10), (w - 10, h / 3), (w / 3, h - 10)) do
        val wi = (y * w + x) * 3
        val gi = (y * w + x) * got.depth
        val (a, b) = ((0 until 3).map(c => want(wi + c) & 0xff), (0 until 3).map(c => gpx(gi + c) & 0xff))
        // give or take colour management
        assert(a.zip(b).forall((p, q) => (p - q).abs <= 8), s"pixel ($x, $y) is $b, the chain gives $a")
    }.get
