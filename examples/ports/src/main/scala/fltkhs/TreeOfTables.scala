// Ported from fltkhs `c-examples/tree-of-tables.c`
//   https://github.com/deech/fltkhs/blob/71af56f7194946a495e0d9d6457470f97988f754/c-examples/tree-of-tables.c
//   Copyright (c) 2013 Aditya Siram. MIT: examples/ports/licenses/fltkhs-MIT.txt
// which was itself ported from FLTK `examples/tree-of-tables.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/tree-of-tables.cxx
//   Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkhs

import fltk.*

/** fltkhs c-examples/tree-of-tables.c (FLTK's examples/tree-of-tables.cxx):
  * tree items whose content is a widget, here math tables drawn in drawCell.
  * The original's `resize` override (max width 718, height unchanged)
  * becomes a resize hook.
  */
object TreeOfTables:
  /** C's printf("%g"): 6 significant digits, no trailing zeros. */
  private def cG(d: Double): String =
    if d.isNaN || d.isInfinite then d.toString
    else if d == 0 then "0"
    else
      val exp = math.floor(math.log10(math.abs(d))).toInt
      if exp < -4 || exp >= 6 then
        val m = BigDecimal(d / math.pow(10, exp)).round(java.math.MathContext(6)).bigDecimal.stripTrailingZeros.toPlainString
        f"${m}e${if exp < 0 then "-" else "+"}${math.abs(exp)}%02d"
      else BigDecimal(d).round(java.math.MathContext(6)).bigDecimal.stripTrailingZeros.toPlainString

  private val PI = 3.14159 // the original's #define

  private def cellText(mode: String, row: Int, col: Int): String = mode match
    case "Addition" => s"${row + col}"
    case "Subtract" => s"${row - col}"
    case "Multiply" => s"${row * col}"
    case "Divide"   => if col == 0 then "N/A" else f"${row.toFloat / col.toFloat}%.2f"
    case "Exponent" => cG(math.pow(row.toFloat, col.toFloat).toFloat.toDouble)
    case "SinCos"   => f"${math.sin((row / 10.0) * PI) * math.cos((col / 10.0) * PI)}%.2f"
    case _          => "???"

  private def initializeTable(table: Table, mode: String): Unit =
    table.begin()
    table.rows = 11
    table.setRowHeightAll(20)
    table.rowHeader = true
    table.cols = 11
    table.setColWidthAll(60)
    table.colHeader = true
    table.colResize = true
    table.end()
    // the original's resize(): at most 718 wide, and the height never changes
    // (the hook runs after the resize, so the height is the one it was made with)
    val height = table.h
    table.resizeCallback { (t, x, y, w, h) =>
      if w > 718 || h != height then t.resize(x, y, math.min(w, 718), height)
    }
    table.drawCell { (t, context, row, col, x, y, w, h) =>
      context match
        case TableContext.StartPage => // before page is drawn..
          Draw.setFont(Font.Helvetica, 10) // set the font for our drawing operations
        case TableContext.ColHeader | TableContext.RowHeader => // Drawing column/row headers
          val v = if context == TableContext.ColHeader then col else row
          val c = if context == TableContext.ColHeader then t.colHeaderColor else t.rowHeaderColor
          Draw.clipped(x, y, w, h) {
            val s = if mode == "SinCos" then f"${(v / 10.0) * PI}%.2f" else s"$v"
            Draw.drawBox(BoxType.ThinUpBox, x, y, w, h, c)
            Draw.setDrawColor(Color.Black)
            Draw.drawTextBox(s, x, y, w, h, Align.Center)
          }
        case TableContext.Cell => // Draw data in cells
          val c = if t.isSelected(row, col) then Color.Yellow else Color.White
          Draw.clipped(x, y, w, h) {
            val s = cellText(mode, row, col)
            Draw.setDrawColor(c); Draw.rectf(x, y, w, h)                                     // bg
            Draw.setDrawColor(Color.Gray0); Draw.drawTextBox(s, x, y, w, h, Align.Center) // text
            Draw.setDrawColor(t.color); Draw.rect(x, y, w, h)                               // box
          }
        case _ => ()
    }

  def main(args: Array[String]): Unit =
    val win = Window(700, 400, "Tree Of Tables")
    win.begin()
    val tree = Tree(10, 10, win.w - 20, win.h - 20)
    tree.root.get.label = "Math Tables"
    tree.itemLabelFont = Font.Courier
    tree.lineSpacing = 4
    tree.itemDrawMode = tree.itemDrawMode | TreeItemDrawMode.LabelAndWidget | TreeItemDrawMode.HeightFromWidget
    tree.selectMode = TreeSelect.None
    tree.widgetMarginLeft = 12
    tree.connectorStyle = TreeConnectorStyle.Dotted
    tree.begin()
    for (path, mode) <- Seq("Arithmetic/Addition" -> "Addition", "Arithmetic/Subtract" -> "Subtract",
                            "Arithmetic/Multiply" -> "Multiply", "Arithmetic/Divide" -> "Divide",
                            "Misc/Exponent" -> "Exponent", "Misc/Sin*Cos" -> "SinCos") do
      val table = Table(0, 0, 500, 156)
      initializeTable(table, mode)
      val item = tree.add(path).get
      item.widget = Some(table)
    tree.end()
    win.end()
    win.makeResizable(true)
    win.show()
    App.run()
