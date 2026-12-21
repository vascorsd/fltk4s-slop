// Ported from FLTK `test/line_style_docs.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/line_style_docs.cxx
//   Copyright 2024 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/line_style_docs.cxx: the picture in the `fl_line_style()` docs.
  * A grid of boxes, one per line style, each with its name and a thin and
  * a thick corner and zigzag drawn in it; the thick width grows with the
  * window.
  */
object LineStyleDocs:
  val sep   = 22             // separation between items
  val width = Array(1, 4)    // line widths (thin + thick/dyn.)
  var textWidth = 0          // the widest name, measured once

  def styleStr(style: Int): String =
    if style == LineStyle.Solid.code then "FL_SOLID"
    else if style == LineStyle.Dash.code then "FL_DASH"
    else if style == LineStyle.Dot.code then "FL_DOT"
    else if style == LineStyle.DashDot.code then "FL_DASHDOT"
    else if style == LineStyle.DashDotDot.code then "FL_DASHDOTDOT"
    else if style == LineStyle.CapFlat.code then "FL_CAP_FLAT"
    else if style == LineStyle.CapRound.code then "FL_CAP_ROUND"
    else if style == LineStyle.CapSquare.code then "FL_CAP_SQUARE"
    else if style == LineStyle.JoinMiter.code then "FL_JOIN_MITER"
    else if style == LineStyle.JoinRound.code then "FL_JOIN_ROUND"
    else if style == LineStyle.JoinBevel.code then "FL_JOIN_BEVEL"
    else "(?)"

  /** The C++ `StyleBox : Fl_Box`: a box with one line style, placed in the
    * grid it's created in. A negative style draws an empty box.
    */
  def styleBox(grid: Grid, style: Int, row: Int, col: Int): Frame =
    val b = Frame(0, 0, 0, 0)
    b.box = BoxType.FlatBox
    b.color = Color.White
    grid.setWidget(b, row, col, GridAlign.Fill)
    b.draw({ o =>
      Draw.drawBox(o.box, o.x, o.y, o.w, o.h, o.color)
      if style >= 0 then
        // set font and measure widest text
        Draw.setFont(Font.Helvetica, 12)
        Draw.setDrawColor(Color.Black)
        if textWidth == 0 then textWidth = Draw.measure("FL_DASHDOTDOT")._1

        // draw the text
        var x = o.x + sep / 2
        Draw.drawText(styleStr(style), x, o.y + o.h / 2 + Draw.height / 2 - 2)

        // calculate dynamic line sizes and widths
        x += textWidth + sep / 2
        val dx = (o.w - textWidth - 5 * sep) / 4 // horizontal distance
        val dy = o.h - sep
        val y  = o.y + sep / 2
        width(1) =
          if dx >= 80 || dy >= 80 then 9
          else if dx >= 60 || dy >= 60 then 8
          else if dx >= 40 || dy >= 40 then 7
          else 5

        // draw the lines: thin, then thick
        for i <- 0 until 2 do
          Draw.setLineStyle(LineStyle(style), width(i))
          Draw.line(x, y, x + dx, y, x + dx, y + dy) // a corner
          x += dx + sep
          Draw.line(x, y, x + dx, y, x, y + dy) // a zigzag
          x += dx + sep

        // restore line settings to default
        Draw.setLineStyle(LineStyle.Solid, 0)
    }, superDraw = false)
    b

  def main(args: Array[String]): Unit =
    val win = DoubleWindow(740, 400, "fl_line_style()")
    win.color = Color.White

    // a grid with a white 4px border and a light gray background (color), so
    // margins and gaps show through
    val grid = Grid(4, 4, win.w - 8, win.h - 8)
    grid.box = BoxType.FlatBox
    grid.color = Color.rgb(0xd0, 0xd0, 0xd0) // 0xd0d0d000
    grid.setLayout(6, 2, 4, 4) // 6 rows, 2 columns, ...

    // first column
    styleBox(grid, LineStyle.Solid.code, 0, 0)
    styleBox(grid, LineStyle.Dash.code, 1, 0)
    styleBox(grid, LineStyle.Dot.code, 2, 0)
    styleBox(grid, LineStyle.DashDot.code, 3, 0)
    styleBox(grid, LineStyle.DashDotDot.code, 4, 0)
    styleBox(grid, -1, 5, 0) // empty box

    // second column
    styleBox(grid, LineStyle.CapFlat.code, 0, 1)
    styleBox(grid, LineStyle.CapRound.code, 1, 1)
    styleBox(grid, LineStyle.CapSquare.code, 2, 1)
    styleBox(grid, LineStyle.JoinMiter.code, 3, 1)
    styleBox(grid, LineStyle.JoinRound.code, 4, 1)
    styleBox(grid, LineStyle.JoinBevel.code, 5, 1)

    grid.end()
    win.end()
    win.resizable(win)
    win.sizeRange(660, 340) // don't allow to shrink too much
    win.show()
    App.run()
