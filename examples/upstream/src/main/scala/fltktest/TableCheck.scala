package fltktest

import fltk.*
import harness.Find

/** Checks [[Table]] from outside: the table's setup; each input, check
  * button and choice changes the setting it names, with the original's
  * limits (`atoi`, negative values clamped or refused with an alert); the
  * cells' texts and colors, read back from an SVG drawing and from the
  * screen; the logged callback line. Clicks on the table stay unchecked
  * (cfltk can't set event data). The starting state is restored at the end.
  */
object TableCheck extends harness.Example:
  def source = harness.Source.fltk("test/table.cxx")
  def run(): Unit = _root_.fltktest.Table.main(Array.empty)

  override def selfTest(): Unit =
    import _root_.fltktest.Table as P
    val demo  = P.gTable
    val table = demo.widget
    val win   = Find.window
    val tty   = P.gTty
    def lines = tty.text().linesIterator.map(_.stripTrailing).filter(_.nonEmpty).toList
    def in(l: String)    = Find.labelled[Input](l)
    def check(l: String) = Find.labelled[CheckButton](l)
    def choice(l: String) = Find.labelled[Choice](l)
    def enter(l: String, v: String): Unit = { val i = in(l); i.value = v; i.doCallback() }
    def toggle(l: String, v: Boolean): Unit = { val c = check(l); c.value = v; c.doCallback() }

    // the alerts, closed as they come
    var alerts = List.empty[String]
    val closer = App.repeat(0.02) { _ =>
      App.modal.filter(_.shown).foreach { w => alerts :+= w.child(0).map(_.label).getOrElse(""); w.hide() }
    }
    try
      // the setup
      assert(table.rows == 500 && table.cols == 500 && table.rowHeight(499) == 20 && table.colWidth(499) == 80, "line 37")
      assert(table.rowHeader && table.colHeader && table.rowResize && table.colResize, "line 38")
      assert(table.rowHeaderWidth == 60 && table.colHeaderHeight == 25 && table.colResizeMin == 4 && table.rowResizeMin == 4, "line 39")
      assert(table.selectionColor == Color.Yellow && table.tableBox == BoxType.NoBox && table.label == "Demo", "line 40")
      assert(table.when == (CallbackTrigger.Release | CallbackTrigger.Changed) && table.selectMode == TableRowSelectMode.Multi, "line 41")
      // the widget box choice shows "Down Frame", but Fl_Table's own box stays
      assert(table.box == BoxType.ThinDownFrame && choice("Widget Box").value == 2, "line 43")
      assert(choice("Table Box").value == 0 && choice("Type").value == 2, "line 44")
      val start = Map("Rows" -> "500", "Row Height" -> "20", "Row Position" -> "1", "Cols" -> "500",
        "Col Width" -> "80", "Col Position" -> "1", "Row Header Width" -> "60",
        "Row Header Color" -> table.rowHeaderColor.code.toString, "Col Header Height" -> "25",
        "Col Header Color" -> table.colHeaderColor.code.toString, "Table Color" -> table.color.code.toString,
        "Cell BG Color" -> Color.White.code.toString, "Cell FG Color" -> Color.Black.code.toString)
      for (l, v) <- start do
        assert(in(l).value == v && in(l).when == CallbackTrigger.Release && in(l).labelSize == 12, s"$l: ${in(l).value}")
      assert(List("Row Headers?", "Row Resize?", "Col Headers?", "Col Resize?").forall(check(_).value))
      assert(table.rowPosition == 0 && table.colPosition == 0 && lines.isEmpty, "line 53")

      // the cells' texts: headers and cells as row/col
      val drawn = Find.drawnTexts(table)
      assert(List("0/0", "1/0", "0/1", "3/4", "20/9").forall(drawn.contains) && !drawn.contains("30/0"), drawn.take(30).toString)

      // rows and columns: atoi, negative counts made 0
      enter("Rows", " 12abc")
      assert(table.rows == 12, "line 61")
      enter("Rows", "-5")
      assert(table.rows == 0 && in("Rows").value == "-5")
      enter("Rows", "30")
      enter("Cols", "x")
      assert(table.cols == 0, "line 66")
      enter("Cols", "10")
      assert(table.rows == 30 && table.cols == 10, "line 68")
      // sizes: negative ones become 0, shown in the input. With FL_WHEN_CHANGED
      // the table's callback runs for each row or column resized
      // (CONTEXT_RC_RESIZE, src/Fl_Table.cxx#L232-L290), and is logged
      def resized(rows: Range, cols: Range): List[String] =
        rows.map(r => s"'Demo' callback: Row=$r Col=0 Context=64 Event=").toList ++
          cols.map(c => s"'Demo' callback: Row=0 Col=$c Context=64 Event=")
      def logged(expected: List[String]): Unit =
        val got = lines
        assert(got.size == expected.size && got.zip(expected).forall((g, e) => g.startsWith(e) && g.endsWith(" InteractiveResize? 0")),
          got.mkString("\n"))
        tty.clearScreenHome(false); tty.clearHistory()
      assert(lines.isEmpty, lines.toString)
      enter("Row Height", "-3")
      assert(table.rowHeight(5) == 0 && in("Row Height").value == "0", "line 71")
      logged(resized(0 until 30, 0 until 0))
      enter("Row Height", "30")
      enter("Col Width", "100")
      assert(table.rowHeight(29) == 30 && table.colWidth(9) == 100, "line 74")
      logged(resized(0 until 30, 0 until 10))
      enter("Col Width", "100") // unchanged: nothing
      assert(lines.isEmpty, lines.toString)
      enter("Row Header Width", "0")
      assert(table.rowHeaderWidth == 1 && in("Row Header Width").value == "1", "line 76")
      enter("Row Header Width", "90")
      enter("Col Header Height", "-1")
      assert(table.colHeaderHeight == 1 && in("Col Header Height").value == "1", "line 79")
      enter("Col Header Height", "40")
      assert(table.rowHeaderWidth == 90 && table.colHeaderHeight == 40, "line 81")

      // positions: in range, or an alert
      enter("Row Position", "7")
      enter("Col Position", "3")
      assert(table.rowPosition == 7 && table.colPosition == 3, "line 86")
      enter("Row Position", "30")
      enter("Col Position", "-1")
      for _ <- 1 to 50 if alerts.size < 2 do App.waitFor(0.02)
      assert(alerts == List("Must be in range 0 thru #rows", "Must be in range 0 thru #cols"), alerts.toString)
      assert(table.rowPosition == 7 && table.colPosition == 3, "line 91")
      enter("Row Position", "0")
      enter("Col Position", "0")

      // headers and resizing
      toggle("Row Headers?", false)
      toggle("Col Resize?", false)
      assert(!table.rowHeader && table.colHeader && table.rowResize && !table.colResize, "line 98")
      toggle("Row Headers?", true)
      toggle("Col Resize?", true)
      assert(table.rowHeader && table.colResize, "line 101")

      // colors: a negative one is refused with an alert
      enter("Row Header Color", "3")
      enter("Col Header Color", "4")
      enter("Table Color", "-2")
      for _ <- 1 to 50 if alerts.size < 3 do App.waitFor(0.02)
      assert(alerts.lift(2).contains("Must be a color >0"), alerts.toString)
      assert(table.rowHeaderColor == Color(3) && table.colHeaderColor == Color(4) && table.color == Color(start("Table Color").toInt), "line 109")
      enter("Table Color", "1")
      enter("Cell BG Color", "2")
      enter("Cell FG Color", "4")
      assert(table.color == Color(1) && demo.getCellBGColor == Color(2) && demo.getCellFGColor == Color(4), "line 113")

      // boxes and the selection mode, picked as a user would
      Find.pickMenuItem(choice("Table Box"), "Shadow Box")
      assert(table.tableBox == BoxType.ShadowBox, "line 117")
      Find.pickMenuItem(choice("Widget Box"), "Embossed Frame")
      assert(table.box == BoxType.EmbossedFrame, "line 119")
      Find.pickMenuItem(choice("Type"), "SelectSingle")
      assert(table.selectMode == TableRowSelectMode.Single, "line 121")
      Find.pickMenuItem(choice("Type"), "SelectMulti")
      assert(table.selectMode == TableRowSelectMode.Multi, "line 123")

      // what is drawn: cell backgrounds, selected rows in the selection color
      table.selectRow(2)
      def middle(ctx: TableContext, r: Int, c: Int): Option[(Int, Int, Int)] =
        win.redraw(); App.flush()
        val (x, y, _, h) = table.findCell(ctx, r, c).get
        val px = Draw.captureWindowPart(win, x + 4, y + h / 2, 1, 1).map { img =>
          try { val d = img.toRgbData; (d(0) & 0xff, d(1) & 0xff, d(2) & 0xff) } finally img.close()
        }
        assert(px.isDefined || !scala.scalanative.meta.LinktimeInfo.isMac, "the screen can't be read back")
        px
      for _ <- 1 to 40 if middle(TableContext.Cell, 0, 0).isEmpty && scala.scalanative.meta.LinktimeInfo.isMac do App.waitFor(0.05)
      middle(TableContext.Cell, 1, 0).foreach(p => assert(p == Color(2).toRgb, s"cell $p"))
      middle(TableContext.Cell, 2, 0).foreach(p => assert(p == Color.Yellow.toRgb, s"selected $p"))
      middle(TableContext.RowHeader, 1, 0).foreach(p => assert(p == Color(3).toRgb, s"row header $p"))
      middle(TableContext.ColHeader, 0, 1).foreach(p => assert(p == Color(4).toRgb, s"col header $p"))
      table.selectAllRows(TableRowSelectFlag.Deselect)
      middle(TableContext.Cell, 2, 0).foreach(p => assert(p == Color(2).toRgb, s"deselected $p"))

      // the table's callback, logged
      table.doCallback()
      val Line = raw"'Demo' callback: Row=(-?\d+) Col=(-?\d+) Context=(\d+) Event=(\d+) InteractiveResize\? 0".r
      assert(lines.size == 1 && Line.matches(lines.head), lines.toString)
      demo.setShowCallbacks(false)
      table.doCallback()
      assert(lines.size == 1, "line 149")
      demo.setShowCallbacks(true)

      // back to the start
      for (l, v) <- start do enter(l, v)
      Find.pickMenuItem(choice("Table Box"), "No Box")
      table.box = BoxType.ThinDownFrame
      choice("Widget Box").value = 2
      tty.clearScreenHome(false)
      tty.clearHistory()
      assert(table.rows == 500 && table.cols == 500 && table.rowPosition == 1 && table.colPosition == 1 && lines.isEmpty, "line 159")
      enter("Row Position", "0")
      enter("Col Position", "0")
      in("Row Position").value = "1"
      in("Col Position").value = "1"
      assert(table.rowPosition == 0 && table.colPosition == 0 && table.color == Color(start("Table Color").toInt), "line 164")
      assert(demo.getCellBGColor == Color.White && demo.getCellFGColor == Color.Black && alerts.size == 3, "line 165")
    finally closer.cancel()
