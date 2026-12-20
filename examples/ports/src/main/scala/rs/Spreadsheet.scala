// Ported from fltk-rs `fltk/examples/spreadsheet.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/spreadsheet.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/ports/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/spreadsheet.rs: a table whose cells are edited with an
  * Input moved over the selected cell; Enter stores the value.
  *
  * Deviation: upstream stores the input's text on every Enter, so an Enter
  * with no cell being edited (the input hidden) writes "" into the last
  * edited cell. Here Enter commits only while the input is shown.
  */
object Spreadsheet:
  // Needed to store cell information during the drawCell call
  final class CellData:
    var row, col, x, y, w, h = 0
    def select(row: Int, col: Int, x: Int, y: Int, w: Int, h: Int): Unit =
      this.row = row; this.col = col; this.x = x; this.y = y; this.w = w; this.h = h

  final class MyTable(inp: Input):
    val table: fltk.Table = fltk.Table().withSize(800 - 10, 600 - 10).centerOfParent()
    val data: Array[Array[String]] = Array.fill(28, 26)("")
    val cell: CellData = CellData()

    table.rows = 28
    table.rowHeader = true
    table.rowResize = true
    table.cols = 26
    table.colHeader = true
    table.setColWidthAll(80)
    table.colResize = true
    table.end()

    // Called when the table is drawn then when it's redrawn due to events
    table.drawCell { (t, ctx, row, col, x, y, w, h) =>
      ctx match
        case TableContext.StartPage => Draw.setFont(Font.Helvetica, 14)
        case TableContext.ColHeader => drawHeader(s"${(col + 65).toChar}", x, y, w, h) // Column titles
        case TableContext.RowHeader => drawHeader(s"${row + 1}", x, y, w, h)          // Row titles
        case TableContext.Cell =>
          if t.isSelected(row, col) then cell.select(row, col, x, y, w, h) // Captures the cell information
          drawData(data(row)(col), x, y, w, h, t.isSelected(row, col))
        case _ => ()
    }

    table.handle { (_, ev) =>
      // Event.Push happens before the focus is moved, thus giving the
      // previous coordinates. Event.Released gives an accurate position.
      if ev == Event.Released then
        inp.resize(cell.x, cell.y, cell.w, cell.h)
        inp.value = data(cell.row)(cell.col)
        inp.show()
        inp.takeFocus()
        inp.redraw()
        true
      else false
    }

    def redraw(): Unit = table.redraw()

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

  def main(args: Array[String]): Unit =
    App.setScheme(Scheme.Gtk)
    val wind = Window().withSize(800, 600)
    // We need an input widget
    val inp = Input()
    inp.hide()

    val table = MyTable(inp)

    wind.makeResizable(true)
    wind.end()
    wind.show()

    wind.handle { (_, ev) =>
      if ev != Event.KeyDown then false
      else if App.eventKey == Key.Enter then
        // Press enter to store the data into the cell
        if inp.visible then
          val c = table.cell
          table.data(c.row)(c.col) = inp.value
          inp.value = ""
          inp.hide()
        true
      else
        table.redraw()
        false
    }

    wind.setCallback { _ =>
      if App.event == Event.Close then App.quit() // Close only when the close button is clicked
    }

    App.run()
