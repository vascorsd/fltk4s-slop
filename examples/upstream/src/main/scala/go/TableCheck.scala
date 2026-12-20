package go

import fltk.*
import harness.Find

/** Checks [[Table]] from outside: a draw shows the headers and all 12 cells
  * (they fit in the table), each holding row + column; and whole rows
  * select, toggle and deselect.
  */
object TableCheck extends harness.Example:
  def source = harness.Source.goFltk("examples/table/main.go")
  def run(): Unit = _root_.go.Table.main(Array.empty)

  override def selfTest(): Unit =
    val table = Find.all[TableRow].head
    // Fl_Table::draw (src/Fl_Table.cxx) draws the row headers, the column
    // headers, then the cells row by row.
    val texts = Find.drawnTexts(table)
    val cells = for r <- 0 until 4; c <- 0 until 3 yield s"${r + c}"
    val headers = (1 to 4).map(r => s"row $r") ++ (1 to 3).map(c => s"col $c")
    assert(texts.takeRight(cells.size) == cells && headers.forall(texts.contains), s"drawn $texts")
    // TableRow: whole-row selection
    table.selectMode = TableRowSelectMode.Multi
    assert(table.selectRow(1) && table.selectRow(3) && !table.selectRow(9))
    assert(table.rowSelected(1) && !table.rowSelected(2) && table.rowSelected(3))
    table.selectRow(1, TableRowSelectFlag.Toggle)
    assert(!table.rowSelected(1))
    table.selectAllRows(TableRowSelectFlag.Deselect)
    assert((0 until 4).forall(!table.rowSelected(_)))
