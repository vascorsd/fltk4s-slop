package fltkexamples

import fltk.*
import harness.Find

/** Checks [[TableWithKeynav]] from outside: an 11x11 table; after a key
  * event the sum shows the selected cells' products, or "(nothing
  * selected)" on grey; "Row selection" sums whole selected rows instead.
  * Selections are made through the table's API (a check can't send keys):
  * the key event then runs the handler as a real key release would.
  */
object TableWithKeynavCheck extends harness.Example:
  def source = harness.Source.fltk("examples/table-with-keynav.cxx")
  def run(): Unit = _root_.fltkexamples.TableWithKeynav.main(Array.empty)

  override def selfTest(): Unit =
    val table = Find.all[TableRow].head
    val sum = Find.all[Output].head
    val rowSelect = Find.labelled[ToggleButton]("Row selection")
    assert(table.rows == 11 && table.cols == 11 && table.rowHeader && table.colHeader)
    assert((0 until 11).forall(i => table.rowHeight(i) == 20 && table.colWidth(i) == 70))
    assert(!App.option(AppOption.ArrowFocus), "arrow focus navigation is still on")
    def shows(text: String, color: Color): Unit =
      assert(sum.value == text && sum.color == color, s"sum '${sum.value}' on ${sum.color.code}")
    shows("(nothing selected)", Color(48))

    // a block of cells: rows 2..4 x columns 3..5, (2+3+4) * (3+4+5)
    table.setSelection(2, 3, 4, 5)
    table.handleEvent(Event.KeyUp)
    shows("108", Color.White)
    assert(table.handleEvent(Event.Unfocus), "the table refused Unfocus")

    // row selection: its own set of rows, none selected yet
    Find.press(rowSelect)
    shows("(nothing selected)", Color(48))
    table.selectRow(3); table.selectRow(5)
    table.handleEvent(Event.KeyUp)
    shows(s"${(3 + 5) * (0 to 10).sum}", Color.White)
    Find.press(rowSelect)
    shows("108", Color.White)
