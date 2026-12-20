// Ported from FLTK `examples/table-with-right-click-menu.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/table-with-right-click-menu.cxx
//   Copyright 2023 Greg Ercolano. Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkexamples

import fltk.*

/** FLTK examples/table-with-right-click-menu.cxx: a 30x26 table; right-click
  * a cell or a column header for a context menu, built on the fly, whose
  * first (inactive) item names what was clicked.
  */
object TableWithRightClickMenu:

  private val MaxRows = 30
  private val MaxCols = 26 // A-Z

  private var table: fltk.Table = null

  // Post context menu at current event x,y
  private def postContextMenu(context: TableContext, row: Int, col: Int): Unit =
    context match
      case TableContext.ColHeader | TableContext.Cell =>
        // Create context sensitive menu label
        val s =
          if context == TableContext.Cell then s"Cell ${('A' + col).toChar}$row"
          else s"Column ${('A' + col).toChar}"
        // Post dynamically created context menu, get user's choice
        val menu = MenuButton(App.eventX, App.eventY, 80, 1)
        try
          menu.addItem(s, Shortcut.None, MenuFlag.MenuDivider | MenuFlag.Inactive)
          menu.addItem("Item 1")
          menu.addItem("Item 2")
          val item = menu.popup()
          item.flatMap(_.label).foreach(l => println(s"You chose '$l'"))
        finally menu.delete() // the C++ menu is a local: gone at the end of the block
      case _ => ()

  // MyTable callback
  private def myCallback(o: fltk.Table): Unit =
    if App.eventButton == 3 then // FL_RIGHT_MOUSE
      postContextMenu(o.callbackContext, o.callbackRow, o.callbackCol)

  // Draw the row/col headings
  //    Make this a dark thin upbox with the text inside.
  private def drawHeader(s: String, x: Int, y: Int, w: Int, h: Int): Unit =
    Draw.clipped(x, y, w, h) {
      Draw.drawBox(BoxType.ThinUpBox, x, y, w, h, table.rowHeaderColor)
      Draw.setDrawColor(Color.Black)
      Draw.drawTextBox(s, x, y, w, h, Align.Center)
    }

  // Draw the cells
  private def drawCell(s: String, x: Int, y: Int, w: Int, h: Int): Unit =
    Draw.clipped(x, y, w, h) {
      Draw.setDrawColor(Color.White); Draw.rectf(x, y, w, h)                         // Draw cell bg
      Draw.setDrawColor(Color.Gray0); Draw.drawTextBox(s, x, y, w, h, Align.Center) // Draw cell text
      Draw.setDrawColor(table.color); Draw.rect(x, y, w, h)                          // Draw box border
    }

  /** MyTable: the table, its options, its cell drawing and its callback. */
  private def myTable(x: Int, y: Int, w: Int, h: Int): fltk.Table =
    val t = fltk.Table(x, y, w, h)
    // Rows
    t.rows = MaxRows            // how many rows
    t.rowHeader = true          // enable row headers (along left)
    t.setRowHeightAll(20)       // default height of rows
    t.rowResize = false         // disable row resizing
    // Cols
    t.cols = MaxCols            // how many columns
    t.colHeader = true          // enable column headers (along top)
    t.setColWidthAll(80)        // default width of columns
    t.colResize = true          // enable column resizing
    t.end()                     // end the Fl_Table group
    // Handle drawing table's cells
    //     Fl_Table calls this function to draw each visible cell in the table.
    t.drawCell { (_, context, row, col, x, y, w, h) =>
      context match
        case TableContext.StartPage => Draw.setFont(Font.Helvetica, 16) // before page is drawn: set the font
        case TableContext.ColHeader => drawHeader(s"${('A' + col).toChar}", x, y, w, h) // "A", "B", "C", etc.
        case TableContext.RowHeader => drawHeader(f"$row%03d:", x, y, w, h)             // "001:", "002:", etc
        case TableContext.Cell      => drawCell(s"${('A' + col).toChar}$row", x, y, w, h)
        case _                      => ()
    }
    t.setCallback(myCallback) // set a callback for the table
    t

  def main(args: Array[String]): Unit =
    val win = DoubleWindow(900, 400, "Table Simple")
    table = myTable(10, 10, 880, 380)
    win.end()
    win.resizable(table)
    win.show()
    App.run()
