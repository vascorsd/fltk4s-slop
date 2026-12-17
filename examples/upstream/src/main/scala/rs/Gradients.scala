// Ported from fltk-rs `fltk/examples/gradients.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/gradients.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import scala.util.Using

import fltk.*

/** fltk-rs examples/gradients.rs: gradients drawn line by line, and one
  * rendered by an SVG built on each draw (closed after drawing here; Rust
  * drops it).
  */
object Gradients extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/gradients.rs")

  private def fontSize: Int = fltk.sys.fl.Fl_font_size() // app::font_size()

  private def label(f: Frame): Unit =
    Draw.setDrawColor(Color.Black)
    Draw.setFont(Font.Helvetica, fontSize)
    Draw.drawText2(f.label, f.x, f.y, f.w, f.h, f.align)

  def verticalGradientFrame(x: Int, y: Int, w: Int, h: Int, col1: Color, col2: Color): Frame =
    val frame = Frame(x, y, w, h, "Vertical")
    frame.draw { f =>
      val imax = f.h
      val d    = if imax > 0 then imax else 1
      for i <- 0 to imax do
        val wt = 1.0 - i.toDouble / d
        Draw.setDrawColor(Color.average(col1, col2, wt).inactive)
        Draw.xyline(f.x, f.y + i, f.x + f.w)
      label(f)
    }
    frame

  def horizontalGradientFrame(x: Int, y: Int, w: Int, h: Int, col1: Color, col2: Color): Frame =
    val frame = Frame(x, y, w, h, "Horizontal")
    frame.draw { f =>
      val imax = f.w
      val d    = if imax > 0 then imax else 1
      for i <- 0 to imax do
        val wt = 1.0 - i.toDouble / d
        Draw.setDrawColor(Color.average(col1, col2, wt).inactive)
        Draw.yxline(f.x + i, f.y, f.y + f.h)
      label(f)
    }
    frame

  def svgGradient(w: Int, h: Int, col1: Color, col2: Color): String =
    val (r1, g1, b1) = col1.inactive.toRgb
    val (r2, g2, b2) = col2.inactive.toRgb
    s"""<svg viewBox='0 0 $w ${h + 1}'>
        <defs>
        <linearGradient id='grad1' x1='0%' y1='0%' x2='0%' y2='100%'>
        <stop offset='0%' style='stop-color:rgb($r1,$g1,$b1);stop-opacity:1' />
        <stop offset='100%' style='stop-color:rgb($r2,$g2,$b2);stop-opacity:1' />
        </linearGradient>
        </defs>
        <rect width='100%' height='100%' fill='url(#grad1)' />
        </svg>"""

  def horizontalSvgGradientFrame(x: Int, y: Int, w: Int, h: Int, col1: Color, col2: Color): Frame =
    val frame = Frame(x, y, w, h, "Svg")
    frame.draw { f =>
      Using.resource(SvgImage.fromData(svgGradient(f.w, f.h, col1, col2)))(_.draw(f.x, f.y, f.w, f.h))
      label(f)
    }
    frame

  private var win: Window = null

  def run(): Unit =
    win = Window().withSize(300, 300)
    verticalGradientFrame(0, 0, 100, 100, Color.Red, Color.Cyan)
    horizontalGradientFrame(100, 0, 100, 100, Color.Red, Color.Cyan)
    horizontalSvgGradientFrame(200, 0, 100, 100, Color.Red, Color.Cyan)
    win.end()
    win.draw({ w =>
      val imax = w.w
      val d    = if imax > 0 then imax else 1
      for i <- 0 to imax do
        val v = 1.0 - i.toDouble / d
        Draw.setDrawColor(Color.average(Color.Red, Color.Blue, v))
        Draw.yxline(i, 0, w.h)
      w.drawChildren()
    }, superDraw = false)
    win.makeResizable(true)
    win.show()
    App.run()

  override def selfTest(): Unit =
    // render the whole window offscreen and check the gradients' ends
    Using.resource(ImageSurface(300, 300)) { surf =>
      surf.draw(win)
      Using.resource(surf.image()) { img =>
        val px = img.toRgbData
        def at(x: Int, y: Int) = { val i = (y * 300 + x) * 3; (px(i) & 0xff, px(i + 1) & 0xff, px(i + 2) & 0xff) }
        // the window background: red on the left, blue on the right
        val (lr, _, lb) = at(1, 200)
        val (rr, _, rb) = at(298, 200)
        assert(lr > 200 && lb < 60 && rr < 60 && rb > 150, s"window gradient: left ${at(1, 200)}, right ${at(298, 200)}")
        // the SVG frame: lighter (inactive red) at the top than cyan-ish at the bottom in blue
        val (_, _, tb) = at(250, 2)
        val (_, _, bb) = at(250, 97)
        assert(bb > tb, s"svg gradient: top ${at(250, 2)}, bottom ${at(250, 97)}")
      }
    }
