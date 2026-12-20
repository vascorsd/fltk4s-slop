// Ported from FLTK `examples/table-with-right-column-stretch-fit.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/table-with-right-column-stretch-fit.cxx
//   Copyright 2010, 2019 Greg Ercolano. Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkexamples

import fltk.*

/** FLTK examples/table-with-right-column-stretch-fit.cxx: a two-column table
  * whose right column always stretches to the table's right edge, so no
  * horizontal scrollbar shows: on resize, and when "+ Row"/"- Row" make the
  * vertical scrollbar come and go.
  *
  * The C++ reads Fl_Table's protected `tox + tow` (right edge of the data
  * area); it's computed here the way Fl_Table::recalc_dimensions() does it
  * (`box.dx`/`box.dw` are Fl::box_dx/dw). The resize() override is a resize hook,
  * which cfltk runs after Fl_Table::resize, as the override does.
  */
object TableWithRightColumnStretchFit extends harness.Example:
  def source = harness.Source.fltk("examples/table-with-right-column-stretch-fit.cxx")

  private var win: DoubleWindow = null
  private var table: fltk.Table = null
  private var more: Button      = null
  private var less: Button      = null

  // Draw the row/col headings
  //    Make this a dark thin upbox with the text inside.
  private def drawHeader(t: fltk.Table, s: String, x: Int, y: Int, w: Int, h: Int): Unit =
    Draw.clipped(x, y, w, h) {
      Draw.drawBox(BoxType.ThinUpBox, x, y, w, h, t.rowHeaderColor)
      Draw.setDrawColor(Color.Black)
      Draw.drawTextBox(s, x, y, w, h, Align.Left)
    }

  // Draw the cell data
  //    Dark gray text on white background with subtle border
  private def drawData(t: fltk.Table, s: String, x: Int, y: Int, w: Int, h: Int): Unit =
    Draw.clipped(x, y, w, h) {
      // Draw cell bg
      Draw.setDrawColor(Color.White); Draw.rectf(x, y, w, h)
      // Draw cell data
      Draw.setDrawColor(Color.Gray0); Draw.drawTextBox(s, x, y, w, h, Align.Left)
      // Draw box border
      Draw.setDrawColor(t.color); Draw.rect(x, y, w, h)
    }

  /** Fl_Table's `tox + tow`: the right edge of the data area, inside the
    * box and left of the vertical scrollbar when it shows.
    */
  private def dataRight(t: fltk.Table): Int =
    val b      = t.box
    val inner  = t.x + b.dx + t.w - b.dw
    val scroll = if t.scrollbarSize != 0 then t.scrollbarSize else App.scrollbarSize
    if t.scrollbar.visible then inner - scroll else inner

  // Fix the right column's size to precisely match width of window
  private def fixColumnSize(t: fltk.Table): Unit =
    if t.rows == 0 then return                                   // early exit if no rows to work with
    t.findCell(TableContext.Cell, 0, 1).foreach { (x, _, w, _) => // get xywh of right column cell in first row
      val off  = (x + w) - dataRight(t)                          // we just need X pos and width. Compute offset from table's outer size
      val oldw = t.colWidth(1)                                   // save old col width
      t.setColWidth(1, oldw - off)                               // set new column width based on offset for perfect fit
    }

  /** MyTable: the table, its options, its cell drawing and its resize handling. */
  private def myTable(x: Int, y: Int, w: Int, h: Int): fltk.Table =
    val t = fltk.Table(x, y, w, h)
    // Rows
    t.rows = 10              // how many rows
    t.rowHeader = false      // disable row headers (along left)
    t.setRowHeightAll(20)    // default height of rows
    t.rowResize = false      // disable interactive row resizing
    // Cols
    t.cols = 2               // how many columns
    t.colHeader = true       // enable column headers (along top)
    t.setColWidth(0, 50)     // fixed width for left column
    t.setColWidth(1, 300)    // fixed width for right column (changed later by FixColumnSize()..)
    t.colResize = false      // disable interactive column resizing
    t.end()                  // end the Fl_Table group
    // Handle drawing table's cells
    t.drawCell { (t, context, row, col, x, y, w, h) =>
      context match
        case TableContext.StartPage => Draw.setFont(Font.Helvetica, 14) // set the font for our drawing operations
        case TableContext.ColHeader =>                                  // Draw column headers
          col match
            case 0 => drawHeader(t, " #Id", x, y, w, h)
            case 1 => drawHeader(t, " Date / Time", x, y, w, h)
            case _ => ()
        case TableContext.RowHeader => ()                               // Draw row headers
        case TableContext.Cell =>                                       // Draw data in cells
          col match
            case 0 => drawData(t, s" #$row", x, y, w, h)
            case 1 => drawData(t, s" 2017-01-02 / 09:20:25.$row", x, y, w, h)
            case _ => ()
        case _ => ()
    }
    fixColumnSize(t)         // apply our auto-column-sizing behavior
    // Handle window resizing: after letting window resize, fix our right most column
    t.resizeCallback((t, _, _, _, _) => fixColumnSize(t))
    t

  // Add more rows
  private def moreCb(table: fltk.Table): Unit =
    table.rows = table.rows + 1
    fixColumnSize(table)

  // Remove rows
  private def lessCb(table: fltk.Table): Unit =
    if table.rows > 0 then table.rows = table.rows - 1
    fixColumnSize(table)

  def run(): Unit =
    win = DoubleWindow(500, 400, "Table With Right Column Stretch Fit")
    table = myTable(10, 10, win.w - 20, 340)
    val t = table
    more = Button(10, 360, 100, 25, "+ Row"); more.setCallback(_ => moreCb(t))
    less = Button(220, 360, 100, 25, "- Row"); less.setCallback(_ => lessCb(t))
    win.end()
    win.resizable(table)
    win.show()
    App.run()

  /** The right column ends at `edge` and no horizontal scrollbar shows. The
    * edges are worked out by hand, not with dataRight: the table's x + w less
    * 1 px of its thin down frame, less the 16 px vertical scrollbar if shown.
    */
  private def checkFit(when: String, edge: Int): Unit =
    val Some((x, _, w, _)) = table.findCell(TableContext.Cell, 0, 1): @unchecked
    assert(x + w == edge, s"$when: right column ends at ${x + w}, expected $edge")
    assert(!table.hscrollbar.visible, s"$when: horizontal scrollbar shows")

  override def selfTest(): Unit =
    assert(table.rows == 10 && !table.scrollbar.visible, s"rows ${table.rows}, vscrollbar ${table.scrollbar.visible}")
    checkFit("at start", 10 + 480 - 1)
    val wide = table.colWidth(1)
    // enough rows for a vertical scrollbar: the column narrows by its width
    for _ <- 1 to 10 do more.doCallback()
    assert(table.rows == 20 && table.scrollbar.visible, s"rows ${table.rows}, vscrollbar ${table.scrollbar.visible}")
    checkFit("with 20 rows", 10 + 480 - 1 - 16)
    assert(table.colWidth(1) < wide, s"column ${table.colWidth(1)} didn't narrow from $wide")
    // and back
    for _ <- 1 to 10 do less.doCallback()
    assert(table.rows == 10 && !table.scrollbar.visible && table.colWidth(1) == wide, s"back to 10 rows: ${table.colWidth(1)}")
    // resizing the window stretches the column with it
    win.resize(win.x, win.y, 700, 400)
    assert(table.w == 680, s"table w ${table.w}")
    checkFit("after resize", 10 + 680 - 1)
    assert(table.colWidth(1) == wide + 200, s"column ${table.colWidth(1)}, expected ${wide + 200}")
    // no rows: nothing to fit, and no crash
    for _ <- 1 to 11 do less.doCallback()
    assert(table.rows == 0)
    for _ <- 1 to 10 do more.doCallback() // back to the start (and for the screenshot)
    checkFit("10 rows again", 10 + 680 - 1)
