// Ported from fltk-rs `fltk/examples/rgb.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/rgb.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/Rgb.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}
import scala.util.Using

import fltk.{ColorDepth, RgbImage, Utils}
import fltk.effect.*
import harness.Check

/** fltk-rs examples/rgb.rs: an XOR pattern computed per draw, pushed through
  * RgbImage's conversions (sRGB, blur, RGBA to RGB) and drawn. All of it is
  * the frame's draw hook (GUI-thread drawing code); the program around it is
  * a resource.
  */
object Rgb extends harness.FpExample:
  def name    = "rs/rgb"
  def mirrors = Some("examples/upstream/src/main/scala/rs/Rgb.scala")

  def pattern(w: Int, h: Int): Array[Byte] =
    val fb = new Array[Byte](w * h * 4)
    for i <- 0 until w * h do
      val (x, y)    = (i % w, i / w)
      val (r, g, b) = Utils.hex2rgb(x ^ y)
      fb(i * 4) = r.toByte; fb(i * 4 + 1) = g.toByte; fb(i * 4 + 2) = b.toByte; fb(i * 4 + 3) = 255.toByte
    fb

  /** Draws counted by the hook (GUI thread only). */
  final class Draws { var n = 0 }

  final case class Ui(win: Window, frame: Frame, draws: Draws)

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      win   <- gui.window(fltk.Window().withSize(400, 400))
      frame <- win.frame(0, 0, 400, 400)
      draws  = Draws()
      _     <- Resource.eval(gui.exec {
                 win.core.makeResizable(true)
                 frame.core.draw { f =>
                   draws.n += 1
                   // every intermediate image is closed (Rust drops them)
                   Using.Manager { use =>
                     val img = use(RgbImage(pattern(f.w, f.h), f.w, f.h, ColorDepth.Rgba8))
                     val s   = use(img.toSrgbImage)
                     val bl  = use(s.blur(50))
                     val out = use(bl.convert(ColorDepth.Rgb8))
                     out.draw(f.x, f.y, f.w, f.h)
                   }.get
                 }
               })
      _     <- Resource.eval(win.show)
    yield Ui(win, frame, draws)

  def awaitDone(ui: Ui): IO[Unit] = ui.win.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    for
      // the conversion chain keeps size and gives the requested depth
      r <- gui.exec {
             Using.Manager { use =>
               val img = use(RgbImage(pattern(64, 32), 64, 32, ColorDepth.Rgba8))
               val out = use(use(use(img.toSrgbImage).blur(8)).convert(ColorDepth.Rgb8))
               (out.w, out.h, out.depth, out.toRgbData)
             }.get
           }
      (w, h, depth, px) = r
      _ <- Check(w == 64 && h == 32 && depth == 3, s"got ${w}x${h}x$depth")
      _ <- Check(px.length == 64 * 32 * 3, s"${px.length} bytes")
      // the middle isn't blurred: pixel (32, 16) is hex2rgb(32 ^ 16) gamma-encoded,
      // and the sRGB curve takes 48 to 255 * (1.055 * (48 / 255)^(1 / 2.4) - 0.055) = 120.1
      (cr, cg, cb) = Utils.hex2rgb(32 ^ 16)
      _ <- Check(cr == 0 && cg == 0 && cb == 48, s"hex2rgb gave ($cr, $cg, $cb)")
      i  = (16 * 64 + 32) * 3
      _ <- Check(px(i) == 0 && px(i + 1) == 0 && (px(i + 2) & 0xff) == 120, s"pixel is ${px.slice(i, i + 3).map(_ & 0xff).toList}")
      _ <- ui.frame.redraw
      // the core version checks this at the deadline
      _ <- Check.eventually(gui.exec(ui.draws.n).flatMap(n => Check(n > 0, "never drawn")))
    yield ()
