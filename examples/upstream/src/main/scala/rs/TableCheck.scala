package rs

import fltk.*
import harness.Find

/** Checks [[Table]] from outside: 30x26 cells of 80 px with resizable
  * headers, selection, and what drawCell draws: column and row titles and
  * each cell's row + col.
  */
object TableCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/table.rs")
  def run(): Unit = _root_.rs.Table.main(Array.empty)

  override def selfTest(): Unit =
    val table = Find.all[fltk.Table].head
    assert(table.rows == 30 && table.cols == 26, s"${table.rows}x${table.cols}")
    assert(table.colWidth(5) == 80 && table.rowHeader && table.colHeader && table.colResize)
    val Some((cx, cy, cw, ch)) = table.findCell(TableContext.Cell, 0, 0): @unchecked
    assert(cw == 80 && ch > 0, s"cell 0,0 is $cw x $ch")
    assert(table.findCell(TableContext.Cell, 99, 0).isEmpty, "row 99 doesn't exist")
    table.setSelection(1, 1, 2, 3)
    assert(table.isSelected(2, 3) && !table.isSelected(0, 0))
    assert(table.trySelection.contains((1, 1, 2, 3)), s"selection ${table.getSelection}")
    table.redraw()
    // drawn by drawCell: "A".."I" over the visible columns, "1".. down the rows,
    // and row + col in the cells ("5" is cell (2, 3), and row 5's title)
    val texts = Find.drawnTexts(table)
    assert(Seq("A", "B", "I").forall(texts.contains), s"column titles: $texts")
    assert(Seq("1", "2", "20").forall(texts.contains), s"row titles: $texts")
    assert(texts.contains("0") && texts.contains("16"), s"cells: $texts")
