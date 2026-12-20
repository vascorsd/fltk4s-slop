// Ported from go-fltk `examples/table/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/table/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/upstream/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package go

import fltk.*

/** go-fltk examples/table/main.go: a TableRow with row and column headers,
  * everything drawn in the drawCell hook.
  */
object Table extends harness.Example:
  def source = harness.Source.goFltk("examples/table/main.go")

  private var table: TableRow = null
  private var drawnCells      = Set.empty[(Int, Int)]

  def run(): Unit =
    val win = Window(300, 200, "")
    table = TableRow(5, 5, 295, 190)
    table.colHeader = true
    table.rowHeader = true
    table.cols = 3
    table.rows = 4
    table.drawCell { (_, tc, row, col, x, y, w, h) =>
      if tc == TableContext.Cell then
        drawnCells += ((row, col))
        Draw.setFont(Font.Helvetica, 14)
        Draw.drawBox(BoxType.FlatBox, x, y, w, h, Color.Black)
        Draw.drawBox(BoxType.FlatBox, x + 1, y + 1, w - 2, h - 2, Color.White)
        Draw.setDrawColor(Color.Black)
        Draw.drawTextBox(s"${row + col}", x, y, w, h, Align.Center)
      if tc == TableContext.RowHeader then
        Draw.setFont(Font.HelveticaBold, 14)
        Draw.drawBox(BoxType.UpBox, x, y, w, h, Color.Background)
        Draw.setDrawColor(Color.Black)
        Draw.drawTextBox(s"row ${row + 1}", x, y, w, h, Align.Center)
      if tc == TableContext.ColHeader then
        Draw.setFont(Font.HelveticaBold, 14)
        Draw.drawBox(BoxType.UpBox, x, y, w, h, Color.Background)
        Draw.setDrawColor(Color.Black)
        Draw.drawTextBox(s"col ${col + 1}", x, y, w, h, Align.Center)
    }
    table.end()
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    // a redraw draws all 12 cells (they fit in the table)
    drawnCells = Set.empty
    table.redraw()
    App.flush()
    val all = (for r <- 0 until 4; c <- 0 until 3 yield (r, c)).toSet
    assert(drawnCells == all, s"drawn $drawnCells")
    // TableRow: whole-row selection
    table.selectMode = TableRowSelectMode.Multi
    assert(table.selectRow(1) && table.selectRow(3) && !table.selectRow(9))
    assert(table.rowSelected(1) && !table.rowSelected(2) && table.rowSelected(3))
    table.selectRow(1, TableRowSelectFlag.Toggle)
    assert(!table.rowSelected(1))
    table.selectAllRows(TableRowSelectFlag.Deselect)
    assert((0 until 4).forall(!table.rowSelected(_)))
