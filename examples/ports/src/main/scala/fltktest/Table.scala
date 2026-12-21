// Ported from FLTK `test/table.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/table.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** exercisetablerow: every setting of an `Fl_Table_Row` (rows, columns,
  * their sizes and scroll positions, headers, colors, boxes and the
  * selection mode) as inputs, check buttons and choices around a 500 by 500
  * table, whose callbacks are logged in a terminal below.
  */
object Table:
  val TerminalHeight = 120

  // Globals
  var gTty: Terminal = null

  // Simple demonstration class to derive from Fl_Table_Row
  final class DemoTable(x: Int, y: Int, w: Int, h: Int, l: String) extends WidgetWrapper[TableRow]:
    val widget: TableRow             = TableRow(x, y, w, h, l)
    private var cellBgcolor: Color   = Color.White // color of cell's bg color
    private var cellFgcolor: Color   = Color.Black // color of cell's fg color
    private var showCallbacks        = false       // set to show callback msgs
    widget.setCallback(_ => eventCallback2())
    widget.end()
    widget.drawCell((t, context, r, c, x, y, w, h) => drawCell(t, context, r, c, x, y, w, h))

    def getCellFGColor: Color          = cellFgcolor
    def getCellBGColor: Color          = cellBgcolor
    def setCellFGColor(v: Color): Unit = cellFgcolor = v
    def setCellBGColor(v: Color): Unit = cellBgcolor = v
    def setShowCallbacks(v: Boolean): Unit = showCallbacks = v

    // Handle drawing all cells in table
    private def drawCell(t: TableRow, context: TableContext, r: Int, c: Int, x: Int, y: Int, w: Int, h: Int): Unit =
      val s = s"$r/$c" // text for each cell
      context match
        case TableContext.StartPage =>
          Draw.setFont(Font.Helvetica, 16)
        case TableContext.ColHeader =>
          Draw.clipped(x, y, w, h) {
            Draw.drawBox(BoxType.ThinUpBox, x, y, w, h, t.colHeaderColor)
            Draw.setDrawColor(Color.Black)
            Draw.drawTextBox(s, x, y, w, h, Align.Center)
          }
        case TableContext.RowHeader =>
          Draw.clipped(x, y, w, h) {
            Draw.drawBox(BoxType.ThinUpBox, x, y, w, h, t.rowHeaderColor)
            Draw.setDrawColor(Color.Black)
            Draw.drawTextBox(s, x, y, w, h, Align.Center)
          }
        case TableContext.Cell =>
          Draw.clipped(x, y, w, h) {
            // BG COLOR
            Draw.setDrawColor(if t.rowSelected(r) then t.selectionColor else cellBgcolor)
            Draw.rectf(x, y, w, h)
            // TEXT
            Draw.setDrawColor(cellFgcolor)
            Draw.drawTextBox(s, x, y, w, h, Align.Center)
            // BORDER
            Draw.setDrawColor(t.color)
            Draw.rect(x, y, w, h)
          }
        case TableContext.Table =>
          gTty.append("TABLE CONTEXT CALLED\n")
        case _ => () // CONTEXT_ENDPAGE, CONTEXT_RC_RESIZE, CONTEXT_NONE

    // Callback whenever someone clicks on different parts of the table
    private def eventCallback2(): Unit =
      val r       = widget.callbackRow
      val c       = widget.callbackCol
      val context = widget.callbackContext
      val name    = if widget.label.nonEmpty then widget.label else "?"
      if showCallbacks then
        gTty.append(s"'$name' callback: Row=$r Col=$c Context=${context.code} Event=${App.event.code} " +
          s"InteractiveResize? ${if widget.isInteractiveResize then 1 else 0}\n")

  // GLOBAL TABLE WIDGET
  var gTable: DemoTable = null
  private def table = gTable.widget

  /** C's `atoi`: optional blanks and sign, then digits; 0 if none. */
  def atoi(s: String): Int =
    val t      = s.dropWhile(c => c == ' ' || (c >= '\t' && c <= '\r'))
    val (sign, rest) = t.headOption match
      case Some('-') => (-1, t.tail)
      case Some('+') => (1, t.tail)
      case _         => (1, t)
    val digits = rest.takeWhile(_.isDigit)
    if digits.isEmpty then 0 else (sign * digits.take(10).toLong).toInt

  def setrowsCb(in: Input): Unit =
    var rows = atoi(in.value)
    if rows < 0 then rows = 0
    table.rows = rows

  def setcolsCb(in: Input): Unit =
    var cols = atoi(in.value)
    if cols < 0 then cols = 0
    table.cols = cols

  def setrowheaderCb(check: CheckButton): Unit = table.rowHeader = check.value
  def setcolheaderCb(check: CheckButton): Unit = table.colHeader = check.value
  def setrowresizeCb(check: CheckButton): Unit = table.rowResize = check.value
  def setcolresizeCb(check: CheckButton): Unit = table.colResize = check.value

  def setpositionrowCb(in: Input): Unit =
    val toprow = atoi(in.value)
    if toprow < 0 || toprow >= table.rows then Dialog.alert("Must be in range 0 thru #rows")
    else table.rowPosition = toprow

  def setpositioncolCb(in: Input): Unit =
    val leftcol = atoi(in.value)
    if leftcol < 0 || leftcol >= table.cols then Dialog.alert("Must be in range 0 thru #cols")
    else table.colPosition = leftcol

  def setrowheaderwidthCb(in: Input): Unit =
    var v = atoi(in.value)
    if v < 1 then { v = 1; in.value = "1" }
    table.rowHeaderWidth = v

  def setcolheaderheightCb(in: Input): Unit =
    var v = atoi(in.value)
    if v < 1 then { v = 1; in.value = "1" }
    table.colHeaderHeight = v

  def setrowheadercolorCb(in: Input): Unit =
    val v = atoi(in.value)
    if v < 0 then Dialog.alert("Must be a color >0")
    else table.rowHeaderColor = Color(v)

  def setcolheadercolorCb(in: Input): Unit =
    val v = atoi(in.value)
    if v < 0 then Dialog.alert("Must be a color >0")
    else table.colHeaderColor = Color(v)

  def setrowheightallCb(in: Input): Unit =
    var v = atoi(in.value)
    if v < 0 then { v = 0; in.value = "0" }
    table.setRowHeightAll(v)

  def setcolwidthallCb(in: Input): Unit =
    var v = atoi(in.value)
    if v < 0 then { v = 0; in.value = "0" }
    table.setColWidthAll(v)

  def settablecolorCb(in: Input): Unit =
    val v = atoi(in.value)
    if v < 0 then Dialog.alert("Must be a color >0")
    else table.color = Color(v)
    table.redraw()

  def setcellfgcolorCb(in: Input): Unit =
    val v = atoi(in.value)
    if v < 0 then Dialog.alert("Must be a color >0")
    else gTable.setCellFGColor(Color(v))
    table.redraw()

  def setcellbgcolorCb(in: Input): Unit =
    val v = atoi(in.value)
    if v < 0 then Dialog.alert("Must be a color >0")
    else gTable.setCellBGColor(Color(v))
    table.redraw()

  def itoa(v: Int): String = v.toString

  def tableboxChoiceCb(b: BoxType): Unit =
    table.tableBox = b
    table.redraw()

  def widgetboxChoiceCb(b: BoxType): Unit =
    table.box = b
    table.resize(table.x, table.y, table.w, table.h)

  def typeChoiceCb(m: TableRowSelectMode): Unit = table.selectMode = m

  val tableboxChoices: List[(String, BoxType)] = List(
    "No Box"          -> BoxType.NoBox,
    "Flat Box"        -> BoxType.FlatBox,
    "Up Box"          -> BoxType.UpBox,
    "Down Box"        -> BoxType.DownBox,
    "Up Frame"        -> BoxType.UpFrame,
    "Down Frame"      -> BoxType.DownFrame,
    "Thin Up Box"     -> BoxType.ThinUpBox,
    "Thin Down Box"   -> BoxType.ThinDownBox,
    "Thin Up Frame"   -> BoxType.ThinUpFrame,
    "Thin Down Frame" -> BoxType.ThinDownFrame,
    "Engraved Box"    -> BoxType.EngravedBox,
    "Embossed Box"    -> BoxType.EmbossedBox,
    "Engraved Frame"  -> BoxType.EngravedFrame,
    "Embossed Frame"  -> BoxType.EmbossedFrame,
    "Border Box"      -> BoxType.BorderBox,
    "Shadow Box"      -> BoxType.ShadowBox,
    "Border Frame"    -> BoxType.BorderFrame)

  val widgetboxChoices: List[(String, BoxType)] = List(
    "No Box"          -> BoxType.NoBox,
    // "Flat Box", "Up Box", "Down Box": commented out in the original
    "Up Frame"        -> BoxType.UpFrame,
    "Down Frame"      -> BoxType.DownFrame,
    // "Thin Up Box", "Thin Down Box"
    "Thin Up Frame"   -> BoxType.ThinUpFrame,
    "Thin Down Frame" -> BoxType.ThinDownFrame,
    // "Engraved Box", "Embossed Box"
    "Engraved Frame"  -> BoxType.EngravedFrame,
    "Embossed Frame"  -> BoxType.EmbossedFrame,
    // "Border Box", "Shadow Box"
    "Border Frame"    -> BoxType.BorderFrame)

  val typeChoices: List[(String, TableRowSelectMode)] = List(
    "SelectNone"   -> TableRowSelectMode.None,
    "SelectSingle" -> TableRowSelectMode.Single,
    "SelectMulti"  -> TableRowSelectMode.Multi)

  private def input(x: Int, y: Int, label: String, value: String, cb: Input => Unit): Input =
    val in = Input(x, y, 120, 25, label)
    in.labelSize = 12
    in.value = value
    in.setCallback(cb)
    in.when = CallbackTrigger.Release
    in

  private def check(x: Int, y: Int, label: String, value: Boolean, cb: CheckButton => Unit): CheckButton =
    val c = CheckButton(x, y, 120, 25, label)
    c.labelSize = 12
    c.setCallback(cb)
    c.value = value
    c

  private def choice[T](x: Int, y: Int, label: String, items: List[(String, T)], cb: T => Unit, value: Int): Choice =
    val c = Choice(x, y, 120, 25, label)
    c.labelSize = 12
    c.textSize = 12
    for (name, v) <- items do c.add(name)(_ => cb(v))
    c.value = value
    c

  def main(args: Array[String]): Unit =
    val win = Window(900, 730 + TerminalHeight, "")

    gTty = Terminal(0, 730, win.w, TerminalHeight, "")

    gTable = DemoTable(20, 20, 860, 460, "Demo")
    table.selectionColor = Color.Yellow
    table.when = CallbackTrigger.Release | CallbackTrigger.Changed
    table.tableBox = BoxType.NoBox
    table.colResizeMin = 4
    table.rowResizeMin = 4

    // ROWS
    table.rowHeader = true
    table.rowHeaderWidth = 60
    table.rowResize = true
    table.rows = 500
    table.setRowHeightAll(20)

    // COLS
    table.cols = 500
    table.colHeader = true
    table.colHeaderHeight = 25
    table.colResize = true
    table.setColWidthAll(80)

    // After initialization, show table's callbacks
    gTable.setShowCallbacks(true)

    // Add children to window
    win.begin()

    // ROW
    input(150, 500, "Rows", itoa(table.rows), setrowsCb)
    input(400, 500, "Row Height", itoa(table.rowHeight(0)), setrowheightallCb)
    input(650, 500, "Row Position", "1", setpositionrowCb)

    // COL
    input(150, 530, "Cols", itoa(table.cols), setcolsCb)
    input(400, 530, "Col Width", itoa(table.colWidth(0)), setcolwidthallCb)
    input(650, 530, "Col Position", "1", setpositioncolCb)

    // ROW HEADER
    input(150, 570, "Row Header Width", itoa(table.rowHeaderWidth), setrowheaderwidthCb)
    input(400, 570, "Row Header Color", itoa(table.rowHeaderColor.code), setrowheadercolorCb)
    check(550, 570, "Row Headers?", table.rowHeader, setrowheaderCb)
    check(700, 570, "Row Resize?", table.rowResize, setrowresizeCb)

    // COL HEADER
    input(150, 600, "Col Header Height", itoa(table.colHeaderHeight), setcolheaderheightCb)
    input(400, 600, "Col Header Color", itoa(table.colHeaderColor.code), setcolheadercolorCb)
    check(550, 600, "Col Headers?", table.colHeader, setcolheaderCb)
    check(700, 600, "Col Resize?", table.colResize, setcolresizeCb)

    choice(150, 640, "Table Box", tableboxChoices, tableboxChoiceCb, 0)
    choice(150, 670, "Widget Box", widgetboxChoices, widgetboxChoiceCb, 2) // down frame

    input(400, 640, "Table Color", itoa(table.color.code), settablecolorCb)
    input(400, 670, "Cell BG Color", itoa(gTable.getCellBGColor.code), setcellbgcolorCb)
    input(400, 700, "Cell FG Color", itoa(gTable.getCellFGColor.code), setcellfgcolorCb)

    choice(650, 640, "Type", typeChoices, typeChoiceCb, 2)

    win.end()
    win.resizable(table)
    win.show()

    App.run()
