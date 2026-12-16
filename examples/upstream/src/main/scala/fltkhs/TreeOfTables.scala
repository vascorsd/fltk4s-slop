package fltkhs

import fltk.*

/** fltkhs c-examples/tree-of-tables.c (FLTK's examples/tree-of-tables.cxx):
  * tree items whose content is a widget, here math tables drawn in drawCell.
  * The original's `resize` override (max width 718) becomes a resize hook.
  */
object TreeOfTables extends harness.Example:
  def source = "fltkhs/c-examples/tree-of-tables.c"

  private var tree: Tree             = null
  private var tables: Map[String, Table] = Map.empty
  private var lastText               = Map.empty[(String, Int, Int), String]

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

  private def cellText(mode: String, row: Int, col: Int): String = mode match
    case "Addition" => s"${row + col}"
    case "Subtract" => s"${row - col}"
    case "Multiply" => s"${row * col}"
    case "Divide"   => if col == 0 then "N/A" else f"${row.toFloat / col.toFloat}%.2f"
    case "Exponent" => cG(math.pow(row.toFloat, col.toFloat).toFloat.toDouble)
    case "SinCos"   => f"${math.sin((row / 10.0) * math.Pi) * math.cos((col / 10.0) * math.Pi)}%.2f"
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
    table.resizeCallback { (t, x, y, w, _) =>
      if w > 718 then t.resize(x, y, 718, t.h) // keep the original's max width
    }
    table.drawCell { (t, context, row, col, x, y, w, h) =>
      context match
        case TableContext.StartPage => // before page is drawn..
          Draw.setFont(Font.Helvetica, 10) // set the font for our drawing operations
        case TableContext.ColHeader | TableContext.RowHeader => // Drawing column/row headers
          val v = if context == TableContext.ColHeader then col else row
          val c = if context == TableContext.ColHeader then t.colHeaderColor else t.rowHeaderColor
          Draw.pushClip(x, y, w, h)
          val s = if mode == "SinCos" then f"${(v / 10.0) * 3.14159}%.2f" else s"$v"
          Draw.drawBox(BoxType.ThinUpBox, x, y, w, h, c)
          Draw.setDrawColor(Color.Black)
          Draw.drawTextBox(s, x, y, w, h, Align.Center)
          Draw.popClip()
        case TableContext.Cell => // Draw data in cells
          val c = if t.isSelected(row, col) then Color.Yellow else Color.White
          Draw.pushClip(x, y, w, h)
          val s = cellText(mode, row, col)
          lastText = lastText.updated((mode, row, col), s)
          Draw.setDrawColor(c); Draw.rectf(x, y, w, h)                                     // bg
          Draw.setDrawColor(Color.Gray0); Draw.drawTextBox(s, x, y, w, h, Align.Center) // text
          Draw.setDrawColor(t.color); Draw.rect(x, y, w, h)                               // box
          Draw.popClip()
        case _ => ()
    }

  def run(): Unit =
    val win = Window(700, 400, "Tree Of Tables")
    win.begin()
    tree = Tree(10, 10, win.w - 20, win.h - 20)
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
      tables += mode -> table
    tree.end()
    win.end()
    win.makeResizable(true)
    win.show()
    App.run()

  override def selfTest(): Unit =
    val item = tree.findItem("Misc/Exponent").get
    assert(item.widget.contains(tables("Exponent")), "item widget")
    // Tree is not a GroupExt in our hierarchy (cfltk exposes Fl_Tree as a widget), so `parent` is None; compare pointers.
    assert(tables.values.forall(t => fltk.sys.widget.Fl_Widget_parent(t.widgetPtr) == tree.raw), "tables are the tree's children")
    assert(tree.root.get.label == "Math Tables" && tree.selectMode == TreeSelect.None)
    tree.redraw()
    App.flush()
    assert(lastText.get(("Addition", 2, 3)).contains("5"), lastText.get(("Addition", 2, 3)).toString)
    assert(cellText("Exponent", 2, 10) == "1024" && cellText("Exponent", 10, 10) == "1e+10" && cellText("Divide", 1, 0) == "N/A")
    val t = tables("Divide")
    t.resize(t.x, t.y, 900, t.h)
    assert(t.w == 718, s"width ${t.w} (max 718)")
