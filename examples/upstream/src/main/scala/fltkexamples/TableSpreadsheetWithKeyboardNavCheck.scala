package fltkexamples

import fltk.*
import harness.Find

/** Checks [[TableSpreadsheetWithKeyboardNav]] from outside: the table, the
  * hidden editing input and the two sliders, set up as the program sets
  * them; the totals the table draws; the sliders changing the number of
  * rows and columns, the totals following; the selection drawn yellow, total
  * cells included, everything else white or "money green" (read back from
  * the window); and Enter in the input storing its value in the cell being
  * edited.
  */
object TableSpreadsheetWithKeyboardNavCheck extends harness.Example:
  def source = harness.Source.fltk("examples/table-spreadsheet-with-keyboard-nav.cxx")
  def run(): Unit = _root_.fltkexamples.TableSpreadsheetWithKeyboardNav.main(Array.empty)

  override def selfTest(): Unit =
    val win   = Find.window
    val table = Find.all[fltk.Table].head
    val input = Find.all[IntInput].head
    val Seq(setcols, setrows) = Find.all[ValueSlider].sortBy(_.w).reverse: @unchecked
    // Texts the table draws. With the values (r+2)*(c+3), a row's total is (r+2)*75, a
    // column's (c+3)*65 and all 4875 at the start: none of them a cell value (at most 132).
    def totals(shown: Seq[String], gone: Seq[String]): Unit =
      val drawn = Find.drawnTexts(table)
      assert(shown.forall(drawn.contains) && !gone.exists(drawn.contains),
        s"totals: ${shown.filterNot(drawn.contains).mkString(",")} not drawn, ${gone.filter(drawn.contains).mkString(",")} still drawn")
    // A cell's background: a patch at its left, away from its right-aligned text.
    // None where the screen can't be read back.
    def background(r: Int, c: Int): Option[Set[(Int, Int, Int)]] =
      win.redraw(); App.flush()
      val (x, y, _, h) = table.findCell(TableContext.Cell, r, c).get
      Draw.captureWindowPart(win, x + 5, y + h / 2 - 2, 4, 4).map { img =>
        try img.toRgbData.grouped(3).map(p => (p(0) & 0xff, p(1) & 0xff, p(2) & 0xff)).toSet finally img.close()
      }
    val yellow = Color.Yellow.toRgb
    val white  = Color.White.toRgb
    val green  = (0xbb, 0xdd, 0xbb)
    def colors(expected: ((Int, Int), (Int, Int, Int))*): Unit =
      for ((r, c), rgb) <- expected; got <- background(r, c) do
        assert(got == Set(rgb), s"cell ($r, $c): ${got.mkString(" ")}, expected $rgb")

    // the setup
    assert(App.option(AppOption.ArrowFocus), "arrow focus")
    assert(table.rows == 11 && table.cols == 11 && table.colWidth(10) == 70 && table.rowHeight(10) == 25 &&
      table.rowHeaderWidth == 70 && table.colHeaderHeight == 25 && table.rowResize && table.colResize,
      s"table ${table.rows}x${table.cols}")
    assert(table.when.has(CallbackTrigger.NotChanged) && table.getSelection == (0, 0, 0, 0), s"selection ${table.getSelection}")
    assert(!input.visible && input.maximumSize == 5 && input.when == CallbackTrigger.EnterKeyAlways &&
      input.color == Color.Background2, s"input ${input.color.name}")
    assert(setrows.typeCode == SliderType.VerticalNice.code && setrows.minimum == 2 && setrows.maximum == 500 &&
      setrows.value == 10 && setrows.when == CallbackTrigger.Changed && !setrows.visibleFocus, "rows slider")
    assert(setcols.typeCode == SliderType.HorizontalNice.code && setcols.minimum == 2 && setcols.maximum == 26 &&
      setcols.value == 10 && setcols.when == CallbackTrigger.Changed && !setcols.visibleFocus, "columns slider")
    totals(Seq("150", "825", "195", "780", "4875"), Nil)

    // the selection: yellow, totals included; the rest white, totals green
    colors((0, 0) -> yellow, (1, 1) -> white, (0, 10) -> green, (10, 10) -> green)
    table.setSelection(9, 9, 10, 10)
    colors((0, 0) -> white, (9, 9) -> yellow, (9, 10) -> yellow, (10, 10) -> yellow, (8, 10) -> green)
    table.setSelection(0, 0, 0, 0)

    // the sliders: 6 columns, then 4 rows, then back
    setcols.value = 5; setcols.doCallback()
    assert(table.cols == 6)
    totals(Seq("1625", "275"), Seq("4875", "825"))  // all: 65*25; row 9: 11*25
    setrows.value = 3; setrows.doCallback()
    assert(table.rows == 4)
    totals(Seq("225"), Seq("1625"))                 // all: 9*25
    setrows.value = 10; setrows.doCallback()
    setcols.value = 10; setcols.doCallback()
    assert(table.rows == 11 && table.cols == 11)
    totals(Seq("4875", "225"), Seq("1625"))         // 225 again: row 1, 3*75

    // Enter in the input stores its value in the cell being edited: none was started,
    // so (0, 0), holding 6. Column A's total and the sum of all follow.
    Find.enter(input, "-12")
    assert(!input.visible, "Enter left the input shown")
    totals(Seq("177", "4857"), Seq("195", "4875"))
    Find.enter(input, "6")
    totals(Seq("195", "4875"), Seq("177", "4857"))

    // Not checked: clicks and keys on cells, which start an edit with the input
    // over the cell (keys also select it and go on to the input), and the arrow
    // keys moving the selection. The table's callback reads the event, and cfltk
    // can't set event data.
