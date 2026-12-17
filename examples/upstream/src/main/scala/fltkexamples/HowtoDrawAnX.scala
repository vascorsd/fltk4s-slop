// Ported from FLTK `examples/howto-draw-an-x.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/howto-draw-an-x.cxx
//   Copyright 2005 by Greg Ercolano. Copyright 1998-2017 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkexamples

import scala.util.Using

import fltk.*

/** FLTK examples/howto-draw-an-x.cxx: a custom widget that draws a black 'X'
  * corner to corner on white, and keeps doing so as the window is resized.
  *
  * The C++ subclasses Fl_Widget and overrides draw(); here a blank
  * `CustomWidget` gets a draw hook that replaces FLTK's drawing.
  */
object HowtoDrawAnX extends harness.Example:
  def source = harness.Source.fltk("examples/howto-draw-an-x.cxx")

  /** DrawX: the X widget. */
  private def drawX(x: Int, y: Int, w: Int, h: Int): CustomWidget =
    val d = CustomWidget(x, y, w, h)
    d.draw({ d =>
      // Draw background - a white filled rectangle
      Draw.setDrawColor(Color.White); Draw.rectf(d.x, d.y, d.w, d.h)
      // Draw black 'X' over base widget's background
      Draw.setDrawColor(Color.Black)
      val (x1, y1) = (d.x, d.y)
      val (x2, y2) = (d.x + d.w - 1, d.y + d.h - 1)
      Draw.line(x1, y1, x2, y2)
      Draw.line(x1, y2, x2, y1)
    }, superDraw = false)
    d

  private var win: DoubleWindow   = null
  private var drawx: CustomWidget = null

  def run(): Unit =
    win = DoubleWindow(200, 200, "Draw X")
    drawx = drawX(10, 10, win.w - 20, win.h - 20) // put our widget 10 pixels within window edges
    drawx.color = Color.White                    // make widget's background white
    win.end()
    win.resizable(drawx)
    win.show()
    App.run()

  // Renders the widget offscreen and checks pixels on and off the diagonals.
  private def checkX(): Unit =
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
    assert(drawx.x == 10 && drawx.w == 180 && drawx.h == 180, s"widget ${drawx.x},${drawx.y},${drawx.w},${drawx.h}")
    checkX()
    // the widget follows the window (it is the resizable), and the X still reaches its corners
    win.resize(win.x, win.y, 320, 240)
    assert(drawx.w == 300 && drawx.h == 220, s"after resize ${drawx.w}x${drawx.h}")
    checkX()
