// Ported from fltk-rs `fltk/examples/fb.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/fb.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/Fb.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Ref, Resource}
import fs2.Stream
import scala.concurrent.duration.*

import fltk.{Draw, PixelBuffer}
import fltk.effect.*
import harness.Check

/** fltk-rs examples/fb.rs: a bouncing circle rendered into a framebuffer
  * that the frame shows without copying.
  *
  * The world is an immutable value; a 16 ms `Stream.fixedRate` scans it
  * forward and renders each state into the buffer on the GUI thread. The
  * pixels live in a [[PixelBuffer]] owned by the frame (freed when it's
  * deleted, like the core port).
  */
object Fb extends harness.FpExample:
  def name    = "rs/fb"
  def mirrors = Some("examples/upstream/src/main/scala/rs/Fb.scala")

  val Width        = 600
  val Height       = 400
  val CircleRadius = 64

  final case class World(circleX: Int, circleY: Int, velocityX: Int, velocityY: Int):
    def update: World =
      val vx = if circleX - CircleRadius <= 0 || circleX + CircleRadius > Width then -velocityX else velocityX
      val vy = if circleY - CircleRadius <= 0 || circleY + CircleRadius > Height then -velocityY else velocityY
      World(circleX + vx, circleY + vy, vx, vy)

  object World:
    val initial = World(300, 200, 5, 5)

  private val Inside  = Array(0xac, 0x00, 0xe6, 0xff).map(_.toByte)
  private val Outside = Array(0x26, 0x00, 0x33, 0xff).map(_.toByte)

  /** Renders `w` into `frame`. GUI thread (the frame draws from it). */
  def draw(w: World, frame: PixelBuffer): Unit =
    val row = new Array[Byte](Width * 4)
    for y <- 0 until Height do
      for x <- 0 until Width do
        val (xd, yd) = (x - w.circleX, y - w.circleY)
        val rgba     = if xd * xd + yd * yd < CircleRadius * CircleRadius then Inside else Outside
        System.arraycopy(rgba, 0, row, x * 4, 4)
      frame.write(row, offset = y * Width * 4)

  /** @param shown the last world rendered, and how many frames were */
  final case class Ui(win: Window, frame: Frame, framebuf: PixelBuffer, shown: Ref[IO, (World, Int)], failed: IO[Nothing])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      win      <- gui.window(fltk.Window().withSize(Width, Height).withLabel("Framebuffer"))
      frame    <- win.child(fltk.Frame(0, 0, Width, Height)) // sizeOfParent()
      _        <- Resource.eval(win.exec(_.makeResizable(true)) >> win.show)
      framebuf <- Resource.eval(frame.exec { f =>
                    val buf = PixelBuffer(Width * Height * 4)
                    Draw.drawRgba(f, buf) // shows the live buffer
                    f.onDelete(() => buf.close())
                    buf
                  })
      shown    <- Resource.eval(Ref[IO].of((World.initial, 0)))
      failed   <- harness.Logic(
                    Stream.fixedRate[IO](16.millis)
                      .scan(World.initial)((w, _) => w.update).drop(1)
                      .evalMap(w => win.exec { wn => draw(w, framebuf); wn.redraw() } >> shown.update((_, n) => (w, n + 1)))
                      .compile.drain)
    yield Ui(win, frame, framebuf, shown, failed)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    def pixel(x: Int, y: Int): IO[List[Int]] =
      gui.exec((0 until 4).map(c => framebuf((y * Width + x) * 4 + c) & 0xff).toList)
    // the core version checks these in finalCheck, at the deadline
    for
      _      <- IO.sleep(500.millis)
      s      <- shown.get
      (w, n)  = s
      _      <- Check(n > 5, s"only $n frames")
      // (a frame drawn since moves the circle 5 px: its centre stays inside)
      centre <- pixel(w.circleX, w.circleY)
      _      <- Check(centre == List(0xac, 0x00, 0xe6, 0xff), s"centre is $centre")
      corner <- pixel(0, 0)
      _      <- Check(corner == List(0x26, 0x00, 0x33, 0xff), s"corner is $corner")
    yield ()
