// Ported from FLTK `examples/table-spreadsheet.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/table-spreadsheet.cxx
//   Copyright 1998-2023 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkexamples

import fltk.*

/** FLTK examples/table-spreadsheet.cxx: a 10x10 spreadsheet of integers with
  * a TOTAL row and column. Clicking a cell (or typing a digit, + or - or
  * Enter on it) moves a single yellow Int_Input over the cell to edit it;
  * Enter or clicking elsewhere stores the value and the totals follow.
  *
  * The C++ Spreadsheet subclasses Fl_Table; here it is a wrapper around one.
  * The table's event callback takes the context/row/col, the event and the
  * way to pass the typed key to the input as parameters, so selfTest can run
  * it without real clicks and key presses.
  *
  * Deviation: ESC ends the event loop (`App.quit()`) instead of calling
  * exit(0), so the program ends normally and cleans up.
  */
object TableSpreadsheet extends harness.Example:
  def source = harness.Source.fltk("examples/table-spreadsheet.cxx")

  private val MaxCols = 10
  private val MaxRows = 10

  final class Spreadsheet(x: Int, y: Int, w: Int, h: Int, l: String = "") extends WidgetWrapper[fltk.Table]:
    val widget: fltk.Table = fltk.Table(x, y, w, h, l)
    private val table = widget
    // single instance of Fl_Int_Input widget (created inside the table, like the C++ one)
    val input: IntInput = IntInput(w / 2, h / 2, 0, 0)
    val values: Array[Array[Int]] = Array.ofDim[Int](MaxRows, MaxCols) // array of data for cells
    var rowEdit, colEdit = 0                                            // row/col being modified

    table.setCallback(_ => eventCallback2())
    table.when = CallbackTrigger.NotChanged | table.when
    // Create input widget that we'll use whenever user clicks on a cell
    input.hide()                                     // hide until needed
    input.setCallback(_ => setValueHide())
    input.when = CallbackTrigger.EnterKeyAlways      // callback triggered when user hits Enter
    input.maximumSize = 5
    input.color = Color.Yellow                       // yellow to standout during editing
    for c <- 0 until MaxCols; r <- 0 until MaxRows do
      values(r)(c) = c + (r * MaxCols)               // initialize cells
    table.end()
    rowEdit = 0; colEdit = 0
    table.setSelection(0, 0, 0, 0)
    table.drawCell((_, context, r, c, x, y, w, h) => drawCell(context, r, c, x, y, w, h))

    // Apply value from input widget to values[row][col] array and hide (done editing)
    def setValueHide(): Unit =
      values(rowEdit)(colEdit) = atoi(input.value)
      input.hide()
      table.window.foreach(_.setCursor(Cursor.Default)) // XXX: if we don't do this, cursor can disappear!

    // Start editing a new cell: move the Fl_Int_Input widget to specified row/column
    //    Preload the widget with the cell's current value,
    //    and make the widget 'appear' at the cell's location.
    def startEditing(r: Int, c: Int): Unit =
      rowEdit = r                                    // Now editing this row/col
      colEdit = c
      table.setSelection(r, c, r, c)                 // Clear any previous multicell selection
      val (cx, cy, cw, ch) = table.findCell(TableContext.Cell, r, c).getOrElse((0, 0, 0, 0)) // Find X/Y/W/H of cell
      input.resize(cx, cy, cw, ch)                   // Move Fl_Input widget there
      val s = values(r)(c).toString                  // Load input widget with cell's current value
      input.value = s
      input.position = 0; input.mark = s.length      // Select entire input field (insert_position(0, strlen(s)))
      input.show()                                   // Show the input widget, now that we've positioned it
      input.takeFocus()                              // Put keyboard focus into the input widget

    // Tell the input widget it's done editing, and to 'hide'
    def doneEditing(): Unit =
      if input.visible then                          // input widget visible, ie. edit in progress?
        setValueHide()                               // Transfer its current contents to cell and hide
        rowEdit = 0                                  // Disable these until needed again
        colEdit = 0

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
        case TableContext.StartPage => ()            // table about to redraw

        case TableContext.ColHeader =>               // table wants us to draw a column heading (C is column)
          Draw.setFont(Font.HelveticaBold, 14)       // set font for heading to bold
          Draw.clipped(x, y, ww, hh) {               // clip region for text
            Draw.drawBox(BoxType.ThinUpBox, x, y, ww, hh, table.colHeaderColor)
            Draw.setDrawColor(Color.Black)
            if c == table.cols - 1 then              // Last column? show 'TOTAL'
              Draw.drawTextBox("TOTAL", x, y, ww, hh, Align.Center)
            else                                     // Not last column? show column letter
              Draw.drawTextBox(s"${('A' + c).toChar}", x, y, ww, hh, Align.Center)
          }

        case TableContext.RowHeader =>               // table wants us to draw a row heading (R is row)
          Draw.setFont(Font.HelveticaBold, 14)       // set font for row heading to bold
          Draw.clipped(x, y, ww, hh) {
            Draw.drawBox(BoxType.ThinUpBox, x, y, ww, hh, table.rowHeaderColor)
            Draw.setDrawColor(Color.Black)
            if r == table.rows - 1 then              // Last row? Show 'Total'
              Draw.drawTextBox("TOTAL", x, y, ww, hh, Align.Center)
            else                                     // Not last row? show row#
              Draw.drawTextBox(s"${r + 1}", x, y, ww, hh, Align.Center)
          }

        case TableContext.Cell =>                    // table wants us to draw a cell
          if r == rowEdit && c == colEdit && input.visible then
            ()                                       // dont draw for cell with input widget over it
          else
            // Background
            if c < table.cols - 1 && r < table.rows - 1 then
              Draw.drawBox(BoxType.ThinUpBox, x, y, ww, hh, if table.isSelected(r, c) then Color.Yellow else Color.White)
            else
              Draw.drawBox(BoxType.ThinUpBox, x, y, ww, hh,
                if table.isSelected(r, c) then Color(0xddffdd00) else Color(0xbbddbb00)) // money green
            // Text
            Draw.clipped(x + 3, y + 3, ww - 6, hh - 6) {
              Draw.setDrawColor(Color.Black)
              if c == table.cols - 1 || r == table.rows - 1 then // Last row or col? Show total
                Draw.setFont(Font.HelveticaBold, 14) // ..in bold font
                val s =
                  if c == table.cols - 1 && r == table.rows - 1 then sumAll() // Last row+col? Total all cells
                  else if c == table.cols - 1 then sumCols(r)                 // Row subtotal
                  else sumRows(c)                                             // Col subtotal
                Draw.drawTextBox(s.toString, x + 3, y + 3, ww - 6, hh - 6, Align.Right)
              else                                   // Not last row or col? Show cell contents
                Draw.setFont(Font.Helvetica, 14)     // ..in regular font
                Draw.drawTextBox(values(r)(c).toString, x + 3, y + 3, ww - 6, hh - 6, Align.Right)
            }

        case TableContext.RcResize =>                // table resizing rows or columns
          if input.visible then
            val (cx, cy, cw, ch) = table.findCell(TableContext.Table, rowEdit, colEdit).getOrElse((0, 0, 0, 0))
            input.resize(cx, cy, cw, ch)
            table.initSizes()

        case _ => ()

    // Callback whenever someone clicks on different parts of the table
    private def eventCallback2(): Unit =
      onTableEvent(table.callbackContext, table.callbackRow, table.callbackCol,
        App.event, App.eventKey, App.eventText, () => input.handleEvent(App.event))

    /** event_callback2's switch. `passKey` hands the typed key to the input
      * (`input->handle(Fl::event())`).
      */
    def onTableEvent(context: TableContext, r: Int, c: Int, event: Event, key: Key, text: String,
                     passKey: () => Unit): Unit =
      context match
        case TableContext.Cell =>                    // A table event occurred on a cell
          event match                                // see what FLTK event caused it
            case Event.Push =>                       // mouse click?
              doneEditing()                          // finish editing previous
              if r != table.rows - 1 && c != table.cols - 1 then // only edit cells not in total's columns
                startEditing(r, c)                   // start new edit
            case Event.KeyDown if key == Key.Escape => // key press in table?
              App.quit()                             // ESC closes app
            case Event.KeyDown =>
              doneEditing()                          // finish any previous editing
              if !(c == table.cols - 1 || r == table.rows - 1) then // no editing of totals column
                text.headOption match
                  case Some('0' | '1' | '2' | '3' | '4' | '5' | '6' | '7' | '8' | '9' | '+' | '-') =>
                    startEditing(r, c)               // start new edit
                    passKey()                        // pass typed char to input
                  case Some('\r' | '\n') =>          // let enter key edit the cell
                    startEditing(r, c)               // start new edit
                  case _ => ()
            case _ => ()
        case TableContext.Table | TableContext.RowHeader | TableContext.ColHeader =>
          doneEditing()                              // done editing, hide
        case _ => ()

  // C's atoi: optional sign and leading digits, 0 if none
  private def atoi(s: String): Int =
    val m = """^\s*([+-]?\d+)""".r.findFirstMatchIn(s)
    m.flatMap(x => x.group(1).toIntOption).getOrElse(0)

  private var sheet: Spreadsheet = null

  def run(): Unit =
    val win   = DoubleWindow(862, 322, "Table Spreadsheet")
    sheet = Spreadsheet(10, 10, win.w - 20, win.h - 20)
    val table = sheet.widget
    table.tabCellNav = true // enable tab navigation of table cells (instead of fltk widgets)
    table.tooltip = "Use keyboard to navigate cells:\n" +
                    "Arrow keys or Tab/Shift-Tab"
    // Table rows
    table.rowHeader = true
    table.rowHeaderWidth = 70
    table.rowResize = true
    table.rows = MaxRows + 1 // +1: leaves room for 'total row'
    table.setRowHeightAll(25)
    // Table cols
    table.colHeader = true
    table.colHeaderHeight = 25
    table.colResize = true
    table.cols = MaxCols + 1 // +1: leaves room for 'total column'
    table.setColWidthAll(70)
    // Show window
    win.end()
    win.resizable(table)
    win.show()
    App.run()

  override def selfTest(): Unit =
    val s     = sheet
    val table = s.widget
    val input = s.input
    assert(table.rows == 11 && table.cols == 11 && table.colWidth(10) == 70 && table.rowHeight(10) == 25)
    assert(input.parentWidget.exists(_.isGroup) && !input.visible && input.maximumSize == 5)
    // initial values c + r*10 and totals
    assert(s.values(2)(3) == 23 && s.sumCols(2) == 245 && s.sumRows(3) == 480 && s.sumAll() == 4950,
      s"totals ${(s.sumCols(2), s.sumRows(3), s.sumAll())}")
    def noKey(): Unit = throw AssertionError("no key should be passed to the input")
    // click cell (2,3): the input appears over it, preloaded and all selected
    s.onTableEvent(TableContext.Cell, 2, 3, Event.Push, Key.None, "", noKey)
    val Some((x, y, w, h)) = table.findCell(TableContext.Cell, 2, 3): @unchecked
    assert(input.visible && (input.x, input.y, input.w, input.h) == (x, y, w, h), s"input at ${(input.x, input.y, input.w, input.h)}")
    assert(input.value == "23" && Set(input.position, input.mark) == Set(0, 2), s"input '${input.value}' ${input.position}..${input.mark}")
    assert(table.getSelection == (2, 3, 2, 3), s"selection ${table.getSelection}")
    // type 100 and press Enter (the input's callback)
    input.value = "100"
    input.doCallback()
    assert(s.values(2)(3) == 100 && !input.visible, s"cell ${s.values(2)(3)}")
    assert(s.sumCols(2) == 322 && s.sumRows(3) == 557 && s.sumAll() == 5027, s"totals ${(s.sumCols(2), s.sumRows(3), s.sumAll())}")
    // clicks on totals don't edit
    s.onTableEvent(TableContext.Cell, 10, 4, Event.Push, Key.None, "", noKey)
    s.onTableEvent(TableContext.Cell, 4, 10, Event.Push, Key.None, "", noKey)
    assert(!input.visible)
    // typing '7' on cell (5,6): starts editing, the key replaces the selected text.
    // The real passKey, input.handleEvent(App.event), needs FLTK's event state
    // (the key's text), which can't be made up here: this one does what it does.
    s.onTableEvent(TableContext.Cell, 5, 6, Event.KeyDown, Key('7'.toInt), "7",
      () => input.replace(input.position min input.mark, input.position max input.mark, "7"))
    assert(input.visible && input.value == "7" && (s.rowEdit, s.colEdit) == (5, 6), s"typed '${input.value}'")
    // clicking a header finishes the edit
    s.onTableEvent(TableContext.ColHeader, -1, 2, Event.Push, Key.None, "", noKey)
    assert(!input.visible && s.values(5)(6) == 7 && (s.rowEdit, s.colEdit) == (0, 0))
    // Enter on a cell edits it; clicking another cell stores the value
    s.onTableEvent(TableContext.Cell, 0, 0, Event.KeyDown, Key.Enter, "\r", noKey)
    assert(input.visible && input.value == "0")
    input.value = "-12"
    s.onTableEvent(TableContext.Cell, 9, 9, Event.Push, Key.None, "", noKey)
    assert(s.values(0)(0) == -12 && input.visible && input.value == "99" && (s.rowEdit, s.colEdit) == (9, 9))
    s.onTableEvent(TableContext.Table, -1, -1, Event.Push, Key.None, "", noKey)
    assert(!input.visible && s.values(9)(9) == 99)
    assert(s.sumAll() == 5027 - 49 - 12, s"sum ${s.sumAll()}")
    // other keys on a cell, and keys on totals, don't edit
    s.onTableEvent(TableContext.Cell, 1, 1, Event.KeyDown, Key('a'.toInt), "a", noKey)
    s.onTableEvent(TableContext.Cell, 10, 1, Event.KeyDown, Key('5'.toInt), "5", noKey)
    assert(!input.visible)
    table.redraw()
