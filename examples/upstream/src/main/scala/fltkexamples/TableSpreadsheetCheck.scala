package fltkexamples

import fltk.*
import harness.Find

/** Checks [[TableSpreadsheet]] from outside: the table and its hidden
  * editing input, set up as the program sets them; the totals the table
  * draws; and Enter in the input storing its value (an integer, sign
  * included) in the cell being edited, with the totals following.
  */
object TableSpreadsheetCheck extends harness.Example:
  def source = harness.Source.fltk("examples/table-spreadsheet.cxx")
  def run(): Unit = _root_.fltkexamples.TableSpreadsheet.main(Array.empty)

  override def selfTest(): Unit =
    val table = Find.all[fltk.Table].head
    val input = Find.all[IntInput].head
    // Texts the table draws, e.g. its totals: sums of a row (45 + 100 r at the start),
    // of a column (450 + 10 c) and of all (4950), which no cell value (0-99) can be.
    def totals(shown: Seq[String], gone: Seq[String]): Unit =
      val drawn = Find.drawnTexts(table)
      assert(shown.forall(drawn.contains) && !gone.exists(drawn.contains),
        s"totals: ${shown.filterNot(drawn.contains).mkString(",")} not drawn, ${gone.filter(drawn.contains).mkString(",")} still drawn")

    assert(table.rows == 11 && table.cols == 11 && table.colWidth(10) == 70 && table.rowHeight(10) == 25,
      s"table ${table.rows}x${table.cols}, last column ${table.colWidth(10)} wide, last row ${table.rowHeight(10)} high")
    assert(table.rowHeaderWidth == 70 && table.colHeaderHeight == 25 && table.tabCellNav,
      s"row headers ${table.rowHeaderWidth} wide, column headers ${table.colHeaderHeight} high, tab navigation ${table.tabCellNav}")
    // the table's callback runs for clicks on the selected cell too
    assert(table.when.has(CallbackTrigger.NotChanged), s"table when ${table.when.name}")
    assert(table.getSelection == (0, 0, 0, 0), s"selection ${table.getSelection}")
    // Fl_Table keeps its children in an internal Fl_Scroll (Fl_Table::add, FL/Fl_Table.H)
    assert(input.parent.exists(p => p.raw == table.raw || p.parent.exists(_.raw == table.raw)) &&
      !input.visible && input.maximumSize == 5,
      s"input: parent ${input.parent}, visible ${input.visible}, maximum size ${input.maximumSize}")
    assert(input.when == CallbackTrigger.EnterKeyAlways && input.color == Color.Yellow,
      s"input when ${input.when.name}, color ${input.color.name}")
    // initial values c + r*10: row 2's total, column D's and all
    totals(Seq("245", "480", "4950"), Nil)

    // Enter in the input stores its value in the cell being edited: none was
    // started, so the first one, (0, 0), where the program starts. Column A's
    // total and the sum of all follow.
    Find.enter(input, "-12")
    assert(!input.visible, "Enter left the input shown")
    totals(Seq("438", "4938"), Seq("450", "4950"))
    Find.enter(input, "0")
    totals(Seq("450", "4950"), Seq("438", "4938"))

    // Not checked: clicks on cells, which start an edit with the input over
    // the cell, preloaded and selected; digits, + and - or Enter typed on a
    // cell starting one; a click on a header or another cell ending it; and
    // totals not being edited. The table's callback reads the event (mouse
    // position, key, typed text), and cfltk can't set event data.
