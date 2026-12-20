// Ported from FLTK `test/animated.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/animated.cxx
//   Copyright 1998-2022 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/Animated.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.
package fltktest

import cats.effect.{IO, Ref, Resource}
import fs2.Stream
import scala.concurrent.duration.*

import fltk.effect.*
import fltk.{ColorDepth, Draw, RgbImage}
import harness.{Check, Logic}

/** FLTK test/animated.cxx: an alpha-blending benchmark. 48 RGBA frames (a
  * fading sphere and a moving translucent blob) drawn 24 times a second over
  * a dark red window, with clipping and a source offset. The frames are a
  * fixed-rate stream (cats-effect's timer); the window draws the current one.
  */
object Animated extends harness.FpExample:
  def name    = "fltktest/animated"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/Animated.scala")

  // These constants define the image dimensions and
  // the number of frames of the animation
  val dim    = 256
  val frames = 48

  // GUI thread only: read by the window's draw hook.
  private var curframe = 0

  final case class Ui(win: Widget[fltk.DoubleWindow], img: IndexedSeq[RgbImage], ticks: Ref[IO, Int], logic: IO[Nothing])

  /** The frames. GUI thread. */
  private def makeImages(): IndexedSeq[RgbImage] =
    val img = new Array[RgbImage](frames)
    for i <- 0 until frames do
      val size = dim * dim * 4
      val data = new Array[Byte](size)

      // First a black box, 10x10 pixels in the top-left corner
      for x <- 0 until 10; y <- 0 until 10 do data(y * dim * 4 + x * 4 + 3) = 255.toByte

      // A fading sphere
      val alpha =
        if i < frames / 2 then (255 * (i / (frames.toFloat / 2))).toInt
        else (255 * (((frames / 2) - (i - frames / 2)) / (frames.toFloat / 2))).toInt
      val spherew = 60
      val spherex = (dim - spherew) / 2
      val maxdist = (spherew / 2) * (spherew / 2)
      for x <- spherex until spherex + spherew; y <- 20 until 20 + spherew do
        val distx = x - (spherex + spherew.toFloat / 2)
        val disty = y - (20 + spherew.toFloat / 2)
        val dist  = distx * distx + disty * disty
        if dist <= maxdist then
          val fill = dist / maxdist
          val grey = (fill * 255).toInt
          var myalpha = alpha
          if fill > 0.9 then myalpha = (myalpha * ((1.0f - fill) * 10).toInt) & 0xff // uchar arithmetic
          data(y * dim * 4 + x * 4 + 0) = grey.toByte
          data(y * dim * 4 + x * 4 + 1) = grey.toByte
          data(y * dim * 4 + x * 4 + 2) = grey.toByte
          data(y * dim * 4 + x * 4 + 3) = myalpha.toByte

      // A moving blob
      val pos     = (i / frames.toFloat) * 2 - 0.5f
      val xoffset = (pos * dim).toInt
      val yoffset = 2 * dim / 3
      val w       = dim / 4
      for x <- -w until w if x + xoffset >= 0 && x + xoffset < dim do
        for y <- yoffset - w until yoffset + w do
          val grey = math.abs(y - yoffset)
          data(y * dim * 4 + (x + xoffset) * 4 + 2) = grey.toByte
          data(y * dim * 4 + (x + xoffset) * 4 + 3) = 127.toByte

      img(i) = RgbImage(data, dim, dim, ColorDepth.Rgba8)
    img.toIndexedSeq

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      // made before the window, so they are closed after it is deleted
      img <- Resource.make(gui.exec(makeImages()))(img => gui.exec(img.foreach(_.close())))
      win <- gui.window(fltk.DoubleWindow(256, 256, "Alpha rendering benchmark, watch CPU use"))
      _   <- Resource.eval(gui.exec {
               curframe = 0
               // Test both cx/cy offset and clipping. Both borders should have a 5-pixel edge,
               // and the upper-left black box should not be visible.
               win.core.draw { w =>
                 Draw.clipped(5, 5, w.w - 5, w.h - 5) {
                   img(curframe).drawExt(0, 0, dim, dim, 5, 5)
                 }
               }
               win.core.color = Color.rgb(142, 0, 0)
             } >> win.show)
      ticks <- Resource.eval(Ref[IO].of(0))
      // the animation: a frame every 1/24 s
      logic <- Logic(Stream.fixedRate[IO]((1000000 / 24).micros)
                 .foreach(_ => gui.exec { win.core.redraw(); curframe = (curframe + 1) % frames } >> ticks.update(_ + 1))
                 .compile.drain)
    yield Ui(win, img, ticks, logic)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.logic).void

  /** Window pixel (x, y) with frame `f` drawn, offscreen. GUI thread. */
  private def pixel(win: fltk.DoubleWindow, f: Int, x: Int, y: Int): (Int, Int, Int) =
    val saved = curframe
    curframe = f
    try Support.pixel(win, x, y)
    finally curframe = saved

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      ok <- gui.exec(img.forall(i => i != null && i.w == dim && i.h == dim && i.depth == 4))
      _ <- Check(ok)
      bg = (142, 0, 0)
      p <- gui.exec {
             val w = win.core
             (pixel(w, 24, 6, 6), pixel(w, 24, 123, 45), pixel(w, 0, 123, 45), pixel(w, 24, 128 - 5 + 0, 2 * dim / 3 - 5 + 40))
           }
      // the source offset (5, 5) and the clip hide the black box at the image's corner
      _ <- Check(p._1 == bg, s"corner is ${p._1}")
      // sphere center: image (128, 50) is drawn at (123, 45); opaque black at
      // the middle frame, fully transparent at frame 0
      _ <- Check(p._2 == (0, 0, 0), s"sphere at frame 24 is ${p._2}")
      _ <- Check(p._3 == bg, s"sphere at frame 0 is ${p._3}")
      // the blob is half transparent blue over the background
      (r, g, b) = p._4
      _ <- Check(r > 40 && r < 120 && g == 0 && b > 10 && b < 60, s"blob is ($r, $g, $b)")
      // (core: in finalCheck)
      _ <- Check.eventually(ticks.get.flatMap(n => Check(n > 0, "the animation timer never ran")))
    yield ()
