package rs

import scala.util.Using

import fltk.*
import harness.Find

/** Checks [[Paint]] from outside: a real mouse push and drag paint a red dot
  * and line on the white canvas, where the mouse went.
  */
object PaintCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/paint.rs")
  def run(): Unit = _root_.rs.Paint.main(Array.empty)

  override def selfTest(): Unit =
    val canvas = Find.all[Frame].head
    assert(canvas.w == 800 - 10 && canvas.h == 600 - 10, s"canvas is ${canvas.w}x${canvas.h}")
    // from (10, 10) to (100, 10) in the canvas
    Find.drag(canvas, Seq((canvas.x + 10, canvas.y + 10), (canvas.x + 100, canvas.y + 10)))
    Using.resource(ImageSurface(canvas.w, canvas.h)) { surf =>
      surf.draw(canvas)
      Using.resource(surf.image()) { img =>
        val (iw, d) = (img.dataW, img.depth)
        val px      = img.toRgbData
        def at(x: Int, y: Int) = { val i = (y * iw + x) * d; (px(i) & 0xff, px(i + 1) & 0xff, px(i + 2) & 0xff) }
        // give or take colour management
        def red(x: Int, y: Int)   = at(x, y) match { case (r, g, b) => r > 200 && g < 60 && b < 60 }
        def white(x: Int, y: Int) = at(x, y) match { case (r, g, b) => r > 240 && g > 240 && b > 240 }
        assert(red(10, 10) && red(50, 10) && red(100, 10), s"line pixels are ${at(10, 10)} ${at(50, 10)} ${at(100, 10)}")
        assert(white(50, 50) && white(150, 10), s"background pixels are ${at(50, 50)} ${at(150, 10)}")
      }
    }
