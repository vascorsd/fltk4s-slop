// Ported from fltk-rs `fltk/examples/rgb.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/rgb.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import scala.util.Using

import fltk.*

/** fltk-rs examples/rgb.rs: an XOR pattern computed per draw, pushed through
  * RgbImage's conversions (sRGB, blur, RGBA to RGB) and drawn.
  */
object Rgb extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/rgb.rs")

  private var frame: Frame = null
  private var draws        = 0

  def pattern(w: Int, h: Int): Array[Byte] =
    val fb = new Array[Byte](w * h * 4)
    for i <- 0 until w * h do
      val (x, y)    = (i % w, i / w)
      val (r, g, b) = Utils.hex2rgb(x ^ y)
      fb(i * 4) = r.toByte; fb(i * 4 + 1) = g.toByte; fb(i * 4 + 2) = b.toByte; fb(i * 4 + 3) = 255.toByte
    fb

  def run(): Unit =
    val wind = Window().withSize(400, 400)
    frame = Frame().sizeOfParent()
    wind.makeResizable(true)
    wind.end()
    wind.show()
    frame.draw { f =>
      draws += 1
      // every intermediate image is closed (Rust drops them)
      Using.Manager { use =>
        val img = use(RgbImage(pattern(f.w, f.h), f.w, f.h, ColorDepth.Rgba8))
        val s   = use(img.toSrgbImage)
        val bl  = use(s.blur(50))
        val out = use(bl.convert(ColorDepth.Rgb8))
        out.draw(f.x, f.y, f.w, f.h)
      }.get
    }
    App.run()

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
    frame.redraw()

  override def finalCheck(): Unit = assert(draws > 0, "never drawn")
