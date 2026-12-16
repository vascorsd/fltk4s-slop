package go

import fltk.*

/** go-fltk examples/table/main.go: a TableRow with row and column headers,
  * everything drawn in the drawCell hook.
  */
object Table extends harness.Example:
  def source = "go-fltk/examples/table/main.go"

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
    table.redraw()
    App.flush()
    assert(drawnCells.contains((0, 0)) && drawnCells.forall((r, c) => r < 4 && c < 3), s"drawn $drawnCells")
    // TableRow: whole-row selection
    table.selectMode = TableRowSelectMode.Multi
    assert(table.selectRow(1) && table.selectRow(3) && !table.selectRow(9))
    assert(table.rowSelected(1) && !table.rowSelected(2) && table.rowSelected(3))
    table.selectRow(1, TableRowSelectFlag.Toggle)
    assert(!table.rowSelected(1))
    table.selectAllRows(TableRowSelectFlag.Deselect)
    assert((0 until 4).forall(!table.rowSelected(_)))
