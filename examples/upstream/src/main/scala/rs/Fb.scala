// Ported from fltk-rs `fltk/examples/fb.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/fb.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/fb.rs: a bouncing circle rendered into a framebuffer
  * that the frame shows without copying.
  *
  * Rust uses `draw_rgba_nocopy` (unsafe: the Vec must outlive the frame) and
  * an idle callback with `app::sleep`. Here the pixels live in a
  * [[PixelBuffer]] (C memory, freed on close; the draw hook fails cleanly
  * after that) and a 16 ms repeating timer drives the frames.
  */
object Fb extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/fb.rs")

  val Width        = 600
  val Height       = 400
  val CircleRadius = 64

  final class World:
    var circleX   = 300
    var circleY   = 200
    var velocityX = 5
    var velocityY = 5

    def update(): Unit =
      if circleX - CircleRadius <= 0 || circleX + CircleRadius > Width then velocityX *= -1
      if circleY - CircleRadius <= 0 || circleY + CircleRadius > Height then velocityY *= -1
      circleX += velocityX
      circleY += velocityY

    private val Inside  = Array(0xac, 0x00, 0xe6, 0xff).map(_.toByte)
    private val Outside = Array(0x26, 0x00, 0x33, 0xff).map(_.toByte)
    private val row     = new Array[Byte](Width * 4)

    def draw(frame: PixelBuffer): Unit =
      for y <- 0 until Height do
        for x <- 0 until Width do
          val (xd, yd) = (x - circleX, y - circleY)
          val rgba     = if xd * xd + yd * yd < CircleRadius * CircleRadius then Inside else Outside
          System.arraycopy(rgba, 0, row, x * 4, 4)
        frame.write(row, offset = y * Width * 4)

  private var framebuf: PixelBuffer = null
  private var world: World          = null
  private var frames                = 0

  def run(): Unit =
    val win   = Window().withSize(Width, Height).withLabel("Framebuffer")
    val frame = Frame().sizeOfParent()
    win.end()
    win.makeResizable(true)
    win.show()

    framebuf = PixelBuffer(Width * Height * 4)
    world = World()
    Draw.drawRgba(frame, framebuf) // shows the live buffer
    frame.onDelete(() => framebuf.close())

    App.repeat(0.016) { _ =>
      world.update()
      world.draw(framebuf)
      frames += 1
      win.redraw()
    }
    App.run()

  private def pixel(x: Int, y: Int): List[Int] =
    (0 until 4).map(c => framebuf((y * Width + x) * 4 + c) & 0xff).toList

  override def finalCheck(): Unit =
    assert(frames > 5, s"only $frames frames")
    assert(pixel(world.circleX, world.circleY) == List(0xac, 0x00, 0xe6, 0xff), s"centre is ${pixel(world.circleX, world.circleY)}")
    assert(pixel(0, 0) == List(0x26, 0x00, 0x33, 0xff), s"corner is ${pixel(0, 0)}")
