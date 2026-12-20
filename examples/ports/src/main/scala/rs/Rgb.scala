// Ported from fltk-rs `fltk/examples/rgb.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/rgb.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/ports/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import scala.util.Using

import fltk.*

/** fltk-rs examples/rgb.rs: an XOR pattern computed per draw, pushed through
  * RgbImage's conversions (sRGB, blur, RGBA to RGB) and drawn.
  */
object Rgb:
  def pattern(w: Int, h: Int): Array[Byte] =
    val fb = new Array[Byte](w * h * 4)
    for i <- 0 until w * h do
      val (x, y)    = (i % w, i / w)
      val (r, g, b) = Utils.hex2rgb(x ^ y)
      fb(i * 4) = r.toByte; fb(i * 4 + 1) = g.toByte; fb(i * 4 + 2) = b.toByte; fb(i * 4 + 3) = 255.toByte
    fb

  def main(args: Array[String]): Unit =
    val wind  = Window().withSize(400, 400)
    val frame = Frame().sizeOfParent()
    wind.makeResizable(true)
    wind.end()
    wind.show()
    frame.draw { f =>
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
