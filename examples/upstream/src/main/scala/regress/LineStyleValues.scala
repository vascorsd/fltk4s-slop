package regress

import scala.util.Using

import fltk.*

/** Line cap and join styles have FLTK's values. cfltk's `Fl_LineStyle`
  * enum gives them in decimal (`CapFlat = 100` ... `JoinBevel = 3000`), but
  * `fl_line_style` reads hex bit fields (`FL_CAP_FLAT = 0x100` ...
  * `FL_JOIN_BEVEL = 0x3000`), so a cap or join asked for with cfltk's
  * values is another (`CapSquare`, 300 = 0x12C, is the flat cap with a stray
  * dash bit). fltk-core's generator now checks these against fl_draw.H.
  * Drawn: a thick line with a square cap reaches past its end, with a flat
  * cap it doesn't.
  */
object LineStyleValues extends harness.Example:
  def source = harness.Source.regression(
    "line cap and join styles have FLTK's values, not cfltk's",
    harness.Ref("FLTK fl_draw.H: FL_CAP_FLAT = 0x100 ... FL_JOIN_BEVEL = 0x3000", harness.Project.Fltk.url("FL/fl_draw.H#L262-L274")),
    harness.Ref("cfltk cfl_enums.h: Fl_LineStyle_CapFlat = 100 ... (decimal)", harness.Project.Cfltk.url("include/cfltk/cfl_enums.h#L99-L111")),
    harness.Ref("our generator checks them against fl_draw.H", "tools/bindgen/Enums.scala"),
  )

  def run(): Unit =
    val win = Window(120, 60, "line styles")
    win.end()
    win.show()
    App.run()

  /** The pixel at (`x`, 10) after drawing a 10 px wide line from (10, 10)
    * to (`toX`, 10) with `style`.
    */
  private def pixel(style: LineStyle, toX: Int, x: Int): (Int, Int, Int) =
    Using.resource(ImageSurface(60, 20)) { s =>
      s.drawing {
        Draw.rectfWithColor(0, 0, 60, 20, Color.White)
        Draw.setDrawColor(Color.Black)
        Draw.setLineStyle(style, 10)
        Draw.line(10, 10, toX, 10)
        Draw.setLineStyle(LineStyle.Solid, 0)
      }
      val img = s.image()
      try
        val px = img.toRgbData
        val i  = (10 * img.dataW + x) * img.depth
        (px(i) & 0xff, px(i + 1) & 0xff, px(i + 2) & 0xff)
      finally img.close()
    }

  /** The pixel 3 px past the end of a line to x = 40. */
  private def pastTheEnd(style: LineStyle) = pixel(style, 40, 43)

  override def selfTest(): Unit =
    val values = List(LineStyle.CapFlat, LineStyle.CapRound, LineStyle.CapSquare,
      LineStyle.JoinMiter, LineStyle.JoinRound, LineStyle.JoinBevel).map(_.code)
    assert(values == List(0x100, 0x200, 0x300, 0x1000, 0x2000, 0x3000), s"values: ${values.map(_.toHexString)}")
    val flat   = pastTheEnd(LineStyle.Solid | LineStyle.CapFlat)
    val square = pastTheEnd(LineStyle.Solid | LineStyle.CapSquare)
    assert(flat == (255, 255, 255), s"a flat cap drew past the end: $flat")
    assert(square == (0, 0, 0), s"a square cap didn't reach past the end: $square")
    // A zero-length line is a dot with a round cap, nothing with a flat one.
    val roundDot = pixel(LineStyle.Solid | LineStyle.CapRound, 10, 10)
    val flatDot  = pixel(LineStyle.Solid | LineStyle.CapFlat, 10, 10)
    assert(roundDot == (0, 0, 0) && flatDot == (255, 255, 255), s"zero-length line: round $roundDot, flat $flatDot")
