package fltkexamples

import fltk.*
import harness.Find

/** Checks [[TableWithRightClickMenu]] from outside: the 30x26 table, its
  * resizing options, and the headings and cells it draws.
  */
object TableWithRightClickMenuCheck extends harness.Example:
  def source = harness.Source.fltk("examples/table-with-right-click-menu.cxx")
  def run(): Unit = _root_.fltkexamples.TableWithRightClickMenu.main(Array.empty)

  override def selfTest(): Unit =
    val table = Find.all[fltk.Table].head
    assert(table.rows == 30 && table.cols == 26 && table.colWidth(25) == 80 && table.rowHeight(29) == 20)
    assert(table.colResize && !table.rowResize)
    // column letters, row numbers "000:" on, cells named by column and row
    val drawn = Find.drawnTexts(table)
    assert(Seq("A", "D", "000:", "005:", "A0", "C5").forall(drawn.contains), s"table draws $drawn")
    assert(App.windows.size == 1, s"${App.windows.size} windows")
    // Not checked: the menu a right click opens on a cell or column header
    // (titled with what was clicked, its title inactive), what it prints when
    // an item is picked or nothing when dismissed, and no menu on row headers
    // or for left clicks: the table's callback reads the mouse button, and
    // cfltk can't set event data.
