// Ported from FLTK `examples/howto-draw-an-x.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/howto-draw-an-x.cxx
//   Copyright 2005 by Greg Ercolano. Copyright 1998-2017 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltkexamples/HowtoDrawAnX.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltkexamples

import cats.effect.{IO, Resource}
import scala.util.Using

import fltk.effect.*
import fltk.{Draw, ImageSurface}

/** FLTK examples/howto-draw-an-x.cxx: a custom widget that draws a black 'X'
  * corner to corner on white, and keeps doing so as the window is resized.
  * The drawing is a draw hook (core code: drawing is synchronous); there is
  * no other logic.
  */
object HowtoDrawAnX extends harness.FpExample:
  def name    = "fltkexamples/howto_draw_an_x"
  def mirrors = Some("examples/upstream/src/main/scala/fltkexamples/HowtoDrawAnX.scala")

  /** DrawX: the X widget. */
  private def drawX(x: Int, y: Int, w: Int, h: Int): fltk.CustomWidget =
    val d = fltk.CustomWidget(x, y, w, h)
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

  final case class Ui(win: Widget[fltk.DoubleWindow], drawx: Widget[fltk.CustomWidget])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      win   <- gui.window(fltk.DoubleWindow(200, 200, "Draw X"))
      drawx <- win.child { val d = drawX(10, 10, 200 - 20, 200 - 20); d.color = Color.White; d } // 10 px within the window edges, white
      _     <- Resource.eval(win.exec(_.resizable(drawx.core)) >> win.show)
    yield Ui(win, drawx)

  def awaitDone(ui: Ui): IO[Unit] = ui.win.closeRequested

  // Renders the widget offscreen and checks pixels on and off the diagonals.
  private def checkX(drawx: fltk.CustomWidget): Unit =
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

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    gui.exec {
      val d = drawx.core
      assert(d.x == 10 && d.w == 180 && d.h == 180, s"widget ${d.x},${d.y},${d.w},${d.h}")
      checkX(d)
      // the widget follows the window (it is the resizable), and the X still reaches its corners
      val w = win.core
      w.resize(w.x, w.y, 320, 240)
      assert(d.w == 300 && d.h == 220, s"after resize ${d.w}x${d.h}")
      checkX(d)
    }
