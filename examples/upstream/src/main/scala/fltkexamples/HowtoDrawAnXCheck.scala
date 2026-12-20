package fltkexamples

import scala.util.Using

import fltk.*
import harness.Find

/** Checks [[HowtoDrawAnX]] from outside: the widget, drawn into an image,
  * has both diagonals on a white background, and still does after the window
  * (whose resizable it is) grows.
  */
object HowtoDrawAnXCheck extends harness.Example:
  def source = harness.Source.fltk("examples/howto-draw-an-x.cxx")
  def run(): Unit = _root_.fltkexamples.HowtoDrawAnX.main(Array.empty)

  // Renders the widget offscreen and checks pixels on and off the diagonals.
  private def checkX(drawx: Widget): Unit =
    val (w, h) = (drawx.w, drawx.h)
    Using.resource(ImageSurface(w, h)) { surf =>
      surf.draw(drawx)
      Using.resource(surf.image()) { img =>
        val px = img.toRgbData
        def dark(x: Int, y: Int) = (px((y * w + x) * 3) & 0xff) < 128
        def onX(x: Int, y: Int) = dark(x, y) || dark(x + 1, y) || dark(x - 1, y)
        val ys = Seq(h / 4, h / 2, 3 * h / 4)
        assert(ys.forall(y => onX(y * (w - 1) / (h - 1), y)), s"no '\\' diagonal at ${w}x$h")
        assert(ys.forall(y => onX((h - 1 - y) * (w - 1) / (h - 1), y)), s"no '/' diagonal at ${w}x$h")
        assert(!dark(w / 2, h / 4) && !dark(w / 4, h / 2), s"background not white at ${w}x$h")
      }
    }

  override def selfTest(): Unit =
    val win   = Find.window
    val drawx = Find.all[CustomWidget].head
    assert(drawx.x == 10 && drawx.w == 180 && drawx.h == 180, s"widget ${drawx.x},${drawx.y},${drawx.w},${drawx.h}")
    checkX(drawx)
    // the widget follows the window (it is the resizable), and the X still reaches its corners
    win.resize(win.x, win.y, 320, 240)
    assert(drawx.w == 300 && drawx.h == 220, s"after resize ${drawx.w}x${drawx.h}")
    checkX(drawx)
