// Ported from FLTK `examples/table-with-keynav.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/table-with-keynav.cxx
//   Copyright 2003, 2012 Greg Ercolano. Copyright 2004 Jean-Marc Lienher. Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkexamples

import fltk.*

/** FLTK examples/table-with-keynav.cxx: a 10x10 multiplication table where
  * cells (or, with "Row selection", whole rows) are selected with the mouse
  * or Shift + arrow keys; the sum of the selected values is shown below.
  * Escape quits (`App.quit()` where the original calls `exit(0)`).
  */
object TableWithKeynav:
  //    Display a 10x10 multiplication table, and allow the user to
  //    make cell or row selections (with mouse or keyboard navigation)
  //    to select areas of the table, and show the sum of the cell's values.
  //    Started with the "testkeyboardnav.cxx" example from the original
  //    Fl_Table project, using Jean-Marc Lienher's additions for keyboard nav.

  // GLOBALS
  var rowselect: ToggleButton = null // toggle to enable row selection
  var table: TableRow = null         // table widget
  var sum: Output = null             // displays sum of user's selection

  /** `MyTable : Fl_Table_Row`. */
  def myTable(x: Int, y: Int, w: Int, h: Int, l: String): TableRow =
    val t = TableRow(x, y, w, h, l)
    // Row init
    t.rowHeader = true
    t.rowHeaderWidth = 70
    t.rowResize = true
    t.rows = 11
    t.setRowHeightAll(20)
    // Col init
    t.colHeader = true
    t.colHeaderHeight = 20
    t.colResize = true
    t.cols = 11
    t.setColWidthAll(70)
    t.end() // Fl_Table derives from Fl_Group, so end() it

    // Handle drawing all cells in table
    t.drawCell { (t, context, r, c, x, y, w, h) =>
      context match
        case TableContext.ColHeader | TableContext.RowHeader =>
          Draw.setFont(Font.HelveticaBold, 14)
          Draw.clipped(x, y, w, h) {
            val col = if context == TableContext.ColHeader then t.colHeaderColor else t.rowHeaderColor
            Draw.drawBox(BoxType.ThinUpBox, x, y, w, h, col)
            Draw.setDrawColor(Color.Black)
            // Draw text for headers
            Draw.drawTextBox(s"${if context == TableContext.ColHeader then c else r}", x, y, w, h, Align.Center)
          }
        case TableContext.Cell =>
          // Keyboard nav and mouse selection highlighting
          val selected = if rowselect.value then t.rowSelected(r) else t.isSelected(r, c)
          Draw.drawBox(BoxType.ThinUpBox, x, y, w, h, if selected then Color.Yellow else Color.White)
          // Draw text for the cell
          Draw.clipped(x + 3, y + 3, w - 6, h - 6) {
            Draw.setFont(Font.Helvetica, 14)
            Draw.setDrawColor(Color.Black)
            Draw.drawTextBox(s"${r * c}", x + 3, y + 3, w - 6, h - 6, Align.Right) // factor row + col for data cells
          }
        case _ => ()
    }

    // Keyboard and mouse events. cfltk runs Fl_Table_Row::handle first and
    // ORs its result with this one's, as `ret` does in the C++.
    t.handle { (t, e) =>
      if e == Event.KeyDown && App.eventKey == Key.Escape then App.quit() // exit(0)
      if e == Event.Push || e == Event.Released || e == Event.KeyUp || e == Event.KeyDown || e == Event.Drag then
        // *don't* indicate we 'handled' these, just update ('handling' prevents e.g. tab nav)
        updateSum(t)
        t.redraw()
        false
      else e == Event.Focus || e == Event.Unfocus // tells FLTK we're interested in keyboard events
    }
    t

  // Update the displayed sum value
  def getSelectionSum(t: TableRow): Int =
    var s = -1
    for r <- 0 until t.rows; c <- 0 until t.cols do
      if (if rowselect.value then t.rowSelected(r) else t.isSelected(r, c)) then
        if s == -1 then s = 0
        s += r * c
    s

  // Update the "Selection sum:" display
  def updateSum(t: TableRow): Unit =
    val s = getSelectionSum(t)
    val text =
      if s == -1 then { sum.color = Color(48); "(nothing selected)" }
      else { sum.color = Color.White; s.toString }
    // Update only if different (lets one copy/paste from sum)
    if text != sum.value then { sum.value = text; sum.redraw() }

  // User changed the 'row select' toggle button
  def rowSelectCb(w: Widget): Unit =
    w.window.foreach(_.redraw()) // redraw with changes applied
    updateSum(table)

  def main(args: Array[String]): Unit =
    App.setOption(AppOption.ArrowFocus, false) // disable arrow focus nav (we want arrows to control cells)
    val win = DoubleWindow(862, 312, "Table With Keynav")
    win.begin()
    // Create table
    table = myTable(10, 30, win.w - 20, win.h - 70, "Times Table")
    table.tooltip = "Use mouse or Shift + Arrow Keys to make selections.\n" +
      "Sum of selected values is shown."
    // Row select toggle button
    rowselect = ToggleButton(140, 10, 12, 12, "Row selection")
    rowselect.align = Align.Left
    rowselect.value = false
    rowselect.selectionColor = Color.Yellow
    rowselect.setCallback(rowSelectCb)
    rowselect.tooltip = "Click to toggle row vs. row/col selection"
    // Selection sum display
    win.end()
    win.begin()
    sum = Output(140, table.y + table.h + 10, 160, 25, "Selection Sum:")
    sum.value = "(nothing selected)"
    sum.color = Color(48)
    sum.tooltip = "This field shows the sum of the selected cells in the table"
    win.end()
    win.resizable(table)
    win.show()
    App.run()
