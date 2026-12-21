// Ported from FLTK `examples/table-as-container.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/table-as-container.cxx
//   Copyright 2010 Greg Ercolano. Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkexamples

import fltk.*

/** FLTK examples/table-as-container.cxx: an `Fl_Table` whose cells are
  * widgets (light buttons in even columns, inputs in odd ones). The table
  * draws only the headers; when it scrolls or a row or column is resized,
  * it moves the widgets onto their cells.
  */
object TableAsContainer:
  def buttonCb(w: Widget): Unit = System.err.println(s"BUTTON: ${w.label}")

  /** The C++ `WidgetTable : Fl_Table`. */
  def widgetTable(x: Int, y: Int, w: Int, h: Int, label: String): Table =
    val t = Table(x, y, w, h, label)
    t.colHeader = true
    t.colResize = true
    t.colHeaderHeight = 25
    t.rowHeader = true
    t.rowResize = true
    t.rowHeaderWidth = 80
    t.end()
    t.drawCell { (t, context, r, c, x, y, w, h) =>
      context match
        case TableContext.StartPage =>
          Draw.setFont(Font.Helvetica, 12) // font used by all headers
        case TableContext.RcResize =>
          var index = 0
          val n = t.children.size
          for r <- 0 until t.rows; c <- 0 until t.cols if index < n do
            t.findCell(TableContext.Table, r, c).foreach((cx, cy, cw, ch) => t.child(index).foreach(_.resize(cx, cy, cw, ch)))
            index += 1
          t.initSizes() // tell group children resized
        case TableContext.RowHeader =>
          Draw.clipped(x, y, w, h) {
            Draw.drawBox(BoxType.ThinUpBox, x, y, w, h, t.rowHeaderColor)
            Draw.setDrawColor(Color.Black)
            Draw.drawTextBox(s"Row $r", x, y, w, h, Align.Center)
          }
        case TableContext.ColHeader =>
          Draw.clipped(x, y, w, h) {
            Draw.drawBox(BoxType.ThinUpBox, x, y, w, h, t.colHeaderColor)
            Draw.setDrawColor(Color.Black)
            Draw.drawTextBox(s"Column $c", x, y, w, h, Align.Center)
          }
        case _ => () // CONTEXT_CELL: fltk draws the widgets
    }
    t

  /** `WidgetTable::SetSize`. */
  def setSize(t: Table, newRows: Int, newCols: Int): Unit =
    t.clear() // clear any previous widgets, if any
    t.rows = newRows
    t.cols = newCols
    t.begin() // start adding widgets to group
    for r <- 0 until newRows; c <- 0 until newCols do
      val (x, y, w, h) = t.findCell(TableContext.Table, r, c).getOrElse((0, 0, 0, 0))
      if (c & 1) == 1 then
        // the input widgets
        val in = Input(x, y, w, h)
        in.value = s"$r.$c"
      else
        // the light buttons
        val butt = LightButton(x, y, w, h)
        butt.label = s"$r/$c "
        butt.align = Align.Center | Align.Inside
        butt.setCallback(buttonCb)
        butt.value = ((r + c * 2) & 4) != 0
    t.end()

  def main(args: Array[String]): Unit =
    val win   = DoubleWindow(940, 500, "Table As Container")
    val table = widgetTable(20, 20, win.w - 40, win.h - 40, "FLTK widget table")
    setSize(table, 50, 50)
    win.end()
    win.resizable(table)
    win.show()
    App.run()
