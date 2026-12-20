package rs

import scala.util.Using

import fltk.*
import harness.Find

/** Checks [[Paint]] from outside: the canvas fills the window but a 5 px
  * border and starts white.
  */
object PaintCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/paint.rs")
  def run(): Unit = _root_.rs.Paint.main(Array.empty)

  override def selfTest(): Unit =
    val canvas = Find.all[Frame].head
    assert(canvas.w == 800 - 10 && canvas.h == 600 - 10, s"canvas is ${canvas.w}x${canvas.h}")
    assert((canvas.x, canvas.y) == (5, 5), s"canvas at ${(canvas.x, canvas.y)}")
    // Not checked: a push and drag painting a red dot and line where the
    // mouse went (the Push and Drag handlers read the mouse position): cfltk
    // can't set event data.
    Using.resource(ImageSurface(canvas.w, canvas.h)) { surf =>
      surf.draw(canvas)
      Using.resource(surf.image()) { img =>
        val (iw, d) = (img.dataW, img.depth)
        val px      = img.toRgbData
        def at(x: Int, y: Int) = { val i = (y * iw + x) * d; (px(i) & 0xff, px(i + 1) & 0xff, px(i + 2) & 0xff) }
        // give or take colour management
        def white(x: Int, y: Int) = at(x, y) match { case (r, g, b) => r > 240 && g > 240 && b > 240 }
        assert(white(10, 10) && white(100, 10) && white(50, 50) && white(150, 10),
          s"canvas pixels are ${at(10, 10)} ${at(100, 10)} ${at(50, 50)} ${at(150, 10)}")
      }
    }
