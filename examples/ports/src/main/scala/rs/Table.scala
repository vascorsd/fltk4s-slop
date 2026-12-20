// Ported from fltk-rs `fltk/examples/table.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/table.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/ports/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/table.rs: a 30x26 table drawn cell by cell in drawCell. */
object Table:
  def main(args: Array[String]): Unit =
    App.setScheme(Scheme.Gtk)
    val wind = Window().withSize(800, 600)
    val table = fltk.Table().withSize(800 - 10, 600 - 10).centerOf(wind)

    table.rows = 30
    table.rowHeader = true
    table.rowResize = true
    table.cols = 26
    table.colHeader = true
    table.setColWidthAll(80)
    table.colResize = true
    table.end()

    wind.makeResizable(true)
    wind.end()
    wind.show()

    // Called when the table is drawn then when it's redrawn due to events
    table.drawCell { (t, ctx, row, col, x, y, w, h) =>
      ctx match
        case TableContext.StartPage => Draw.setFont(Font.Helvetica, 14)
        case TableContext.ColHeader => drawHeader(s"${(col + 65).toChar}", x, y, w, h) // Column titles
        case TableContext.RowHeader => drawHeader(s"${row + 1}", x, y, w, h)          // Row titles
        case TableContext.Cell      => drawData(s"${row + col}", x, y, w, h, t.isSelected(row, col)) // Data in cells
        case _                      => ()
    }

    App.run()

  private def drawHeader(txt: String, x: Int, y: Int, w: Int, h: Int): Unit =
    Draw.clipped(x, y, w, h) {
      Draw.drawBox(BoxType.ThinUpBox, x, y, w, h, Color.FrameDefault)
      Draw.setDrawColor(Color.Black)
      Draw.setFont(Font.Helvetica, 14)
      Draw.drawTextBox(txt, x, y, w, h, Align.Center)
    }

  // The selected flag sets the color of the cell to a grayish color, otherwise white
  private def drawData(txt: String, x: Int, y: Int, w: Int, h: Int, selected: Boolean): Unit =
    Draw.clipped(x, y, w, h) {
      Draw.setDrawColor(if selected then Color.fromHex(0xd3d3d3) else Color.White)
      Draw.rectf(x, y, w, h)
      Draw.setDrawColor(Color.Gray0)
      Draw.setFont(Font.Helvetica, 14)
      Draw.drawTextBox(txt, x, y, w, h, Align.Center)
      Draw.rect(x, y, w, h)
    }
