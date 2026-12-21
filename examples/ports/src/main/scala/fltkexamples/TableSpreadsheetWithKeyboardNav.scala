// Ported from FLTK `examples/table-spreadsheet-with-keyboard-nav.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/table-spreadsheet-with-keyboard-nav.cxx
//   Copyright 1998-2023 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkexamples

import fltk.*

/** FLTK examples/table-spreadsheet-with-keyboard-nav.cxx: a spreadsheet of
  * integers with a TOTAL row and column, its size set by two sliders (up to
  * 500 rows and 26 columns). The arrow keys and the mouse select cells,
  * drawn yellow; clicking a cell, or typing on one, moves a single Int_Input
  * over it to edit it, and Enter stores the value.
  *
  * The C++ Spreadsheet subclasses Fl_Table; here it is a wrapper around one.
  *
  * Deviation: ESC ends the event loop (`App.quit()`) instead of calling
  * exit(0), so the program ends normally and cleans up.
  */
object TableSpreadsheetWithKeyboardNav:
  val MaxCols = 26
  val MaxRows = 500

  final class Spreadsheet(x: Int, y: Int, w: Int, h: Int, l: String = "") extends WidgetWrapper[fltk.Table]:
    val widget: fltk.Table = fltk.Table(x, y, w, h, l)
    private val table = widget
    private val input: IntInput = IntInput(w / 2, h / 2, 0, 0) // single instance of Fl_Int_Input widget
    private val values = Array.ofDim[Int](MaxRows, MaxCols)    // array of data for cells
    private var rowEdit, colEdit = 0                           // row/col being modified
    private var sLeft, sTop, sRight, sBottom = 0               // kb nav + mouse selection

    table.setCallback(_ => eventCallback2())
    table.when = CallbackTrigger.NotChanged | table.when
    // Create input widget that we'll use whenever user clicks on a cell
    input.hide()
    input.setCallback(_ => setValueHide())
    input.when = CallbackTrigger.EnterKeyAlways          // callback triggered when user hits Enter
    input.maximumSize = 5
    rowEdit = 0; colEdit = 0
    sLeft = 0; sTop = 0; sRight = 0; sBottom = 0
    for c <- 0 until MaxCols; r <- 0 until MaxRows do
      values(r)(c) = (r + 2) * (c + 3)                   // initialize cells
    table.end()
    table.drawCell((_, context, r, c, x, y, w, h) => drawCell(context, r, c, x, y, w, h))

    // Apply value from input widget to values[row][col] array and hide (done editing)
    def setValueHide(): Unit =
      values(rowEdit)(colEdit) = atoi(input.value)
      input.hide()
      table.window.foreach(_.setCursor(Cursor.Default))  // XXX: if we don't do this, cursor can disappear!

    // Start editing a new cell: move the Fl_Int_Input widget to specified row/column
    //    Preload the widget with the cell's current value,
    //    and make the widget 'appear' at the cell's location.
    def startEditing(r: Int, c: Int): Unit =
      rowEdit = r                                        // Now editing this row/col
      colEdit = c
      val (cx, cy, cw, ch) = table.findCell(TableContext.Cell, r, c).getOrElse((0, 0, 0, 0)) // Find X/Y/W/H of cell
      input.resize(cx, cy, cw, ch)                       // Move Fl_Input widget there
      val s = values(r)(c).toString                      // Load input widget with cell's current value
      input.value = s
      input.position = 0; input.mark = s.length          // Select entire input field (insert_position(0, strlen(s)))
      input.show()                                       // Show the input widget, now that we've positioned it
      input.takeFocus()

    // Tell the input widget it's done editing, and to 'hide'
    def doneEditing(): Unit =
      if input.visible then                              // input widget visible, ie. edit in progress?
        setValueHide()                                   // Transfer its current contents to cell and hide

    // Return the sum of all rows in this column
    def sumRows(c: Int): Int =
      (0 until table.rows - 1).map(r => values(r)(c)).sum // -1: don't include cell data in 'totals' column
    // Return the sum of all cols in this row
    def sumCols(r: Int): Int =
      (0 until table.cols - 1).map(c => values(r)(c)).sum // -1: don't include cell data in 'totals' column
    // Return the sum of all cells in table
    def sumAll(): Int =
      (for c <- 0 until table.cols - 1; r <- 0 until table.rows - 1 yield values(r)(c)).sum

    // Handle drawing all cells in table
    private def drawCell(context: TableContext, r: Int, c: Int, x: Int, y: Int, ww: Int, hh: Int): Unit =
      context match
        case TableContext.StartPage =>                   // table about to redraw
          // Get kb nav + mouse 'selection region' for use below
          val (t, l, b, rt) = table.getSelection
          sTop = t; sLeft = l; sBottom = b; sRight = rt

        case TableContext.ColHeader =>                   // table wants us to draw a column heading (C is column)
          Draw.setFont(Font.HelveticaBold, 14)           // set font for heading to bold
          Draw.clipped(x, y, ww, hh) {                   // clip region for text
            Draw.drawBox(BoxType.ThinUpBox, x, y, ww, hh, table.colHeaderColor)
            Draw.setDrawColor(Color.Black)
            if c == table.cols - 1 then                  // Last column? show 'TOTAL'
              Draw.drawTextBox("TOTAL", x, y, ww, hh, Align.Center)
            else                                         // Not last column? show column letter
              Draw.drawTextBox(s"${('A' + c).toChar}", x, y, ww, hh, Align.Center)
          }

        case TableContext.RowHeader =>                   // table wants us to draw a row heading (R is row)
          Draw.setFont(Font.HelveticaBold, 14)           // set font for row heading to bold
          Draw.clipped(x, y, ww, hh) {
            Draw.drawBox(BoxType.ThinUpBox, x, y, ww, hh, table.rowHeaderColor)
            Draw.setDrawColor(Color.Black)
            if r == table.rows - 1 then                  // Last row? Show 'Total'
              Draw.drawTextBox("TOTAL", x, y, ww, hh, Align.Center)
            else                                         // Not last row? show row#
              Draw.drawTextBox(s"${r + 1}", x, y, ww, hh, Align.Center)
          }

        case TableContext.Cell =>                        // table wants us to draw a cell
          if r == rowEdit && c == colEdit && input.visible then
            ()                                           // dont draw for cell with input widget over it
          else
            // Background
            // Keyboard nav and mouse selection highlighting
            if r >= sTop && r <= sBottom && c >= sLeft && c <= sRight then
              Draw.drawBox(BoxType.ThinUpBox, x, y, ww, hh, Color.Yellow)
            else if c < table.cols - 1 && r < table.rows - 1 then
              Draw.drawBox(BoxType.ThinUpBox, x, y, ww, hh, Color.White)
            else
              Draw.drawBox(BoxType.ThinUpBox, x, y, ww, hh, Color(0xbbddbb00)) // money green
            // Text
            Draw.clipped(x + 3, y + 3, ww - 6, hh - 6) {
              Draw.setDrawColor(Color.Black)
              if c == table.cols - 1 || r == table.rows - 1 then // Last row or col? Show total
                Draw.setFont(Font.HelveticaBold, 14)     // ..in bold font
                val s =
                  if c == table.cols - 1 && r == table.rows - 1 then sumAll() // Last row+col? Total all cells
                  else if c == table.cols - 1 then sumCols(r)                 // Row subtotal
                  else sumRows(c)                                             // Col subtotal
                Draw.drawTextBox(s.toString, x + 3, y + 3, ww - 6, hh - 6, Align.Right)
              else                                       // Not last row or col? Show cell contents
                Draw.setFont(Font.Helvetica, 14)         // ..in regular font
                Draw.drawTextBox(values(r)(c).toString, x + 3, y + 3, ww - 6, hh - 6, Align.Right)
            }

        case TableContext.RcResize =>                    // table resizing rows or columns
          if input.visible then
            val (cx, cy, cw, ch) = table.findCell(TableContext.Table, rowEdit, colEdit).getOrElse((0, 0, 0, 0))
            if !(cx == input.x && cy == input.y && cw == input.w && ch == input.h) then // no change? ignore
              input.resize(cx, cy, cw, ch)

        case _ => ()

    // Callback whenever someone clicks on different parts of the table
    private def eventCallback2(): Unit =
      val r = table.callbackRow
      val c = table.callbackCol
      table.callbackContext match
        case TableContext.Cell =>                        // A table event occurred on a cell
          App.event match                                // see what FLTK event caused it
            case Event.Push =>                           // mouse click?
              doneEditing()                              // finish editing previous
              if r != table.rows - 1 && c != table.cols - 1 then // only edit cells not in total's columns
                startEditing(r, c)                       // start new edit
            case Event.KeyDown =>                        // key press in table?
              if App.eventKey == Key.Escape then App.quit() // ESC closes app
              else if !(c == table.cols - 1 || r == table.rows - 1) then // no editing of totals column
                doneEditing()                            // finish any previous editing
                table.setSelection(r, c, r, c)           // select the current cell
                startEditing(r, c)                       // start new edit
                if !App.eventText.startsWith("\r") then
                  input.handleEvent(App.event)           // pass keypress to input widget
            case _ => ()
        case TableContext.Table | TableContext.RowHeader | TableContext.ColHeader =>
          doneEditing()                                  // done editing, hide
        case _ => ()

  // C's atoi: optional sign and leading digits, 0 if none
  private def atoi(s: String): Int =
    """^\s*([+-]?\d+)""".r.findFirstMatchIn(s).flatMap(_.group(1).toIntOption).getOrElse(0)

  def main(args: Array[String]): Unit =
    App.setOption(AppOption.ArrowFocus, true)            // we want arrow keys to navigate table's widgets
    val win   = DoubleWindow(922, 382, "Table Spreadsheet with Keyboard Navigation")
    val sheet = Spreadsheet(20, 20, win.w - 80, win.h - 80)
    val table = sheet.widget
    // Table rows
    table.rowHeader = true
    table.rowHeaderWidth = 70
    table.rowResize = true
    table.rows = 11
    table.setRowHeightAll(25)
    // Table cols
    table.colHeader = true
    table.colHeaderHeight = 25
    table.colResize = true
    table.cols = 11
    table.setColWidthAll(70)
    table.setSelection(0, 0, 0, 0)                       // select top/left cell

    // Add children to window
    win.begin()

    // Row slider
    val setrows = ValueSlider(win.w - 40, 20, 20, win.h - 80, "")
    setrows.typeCode = SliderType.VerticalNice.code
    setrows.setBounds(2, MaxRows)
    setrows.setStep(1)
    setrows.value = table.rows - 1
    setrows.setCallback { in =>                          // Change number of rows
      table.rows = in.value.toInt + 1
      table.redraw()
    }
    setrows.when = CallbackTrigger.Changed
    setrows.visibleFocus = false

    // Column slider
    val setcols = ValueSlider(20, win.h - 40, win.w - 80, 20, "")
    setcols.typeCode = SliderType.HorizontalNice.code
    setcols.setBounds(2, MaxCols)
    setcols.setStep(1)
    setcols.value = table.cols - 1
    setcols.setCallback { in =>                          // Change number of columns
      table.cols = in.value.toInt + 1
      table.redraw()
    }
    setcols.when = CallbackTrigger.Changed
    setcols.visibleFocus = false

    win.end()
    win.resizable(table)
    win.show()

    App.run()
