package fltkexamples

import fltk.*
import harness.Find

/** Checks [[TableSpreadsheet]] from outside, with real clicks and keys: a
  * click on a cell puts the input over it, preloaded and selected; typing
  * and Enter store the value, and the drawn totals follow; totals aren't
  * edited; a digit typed on a cell starts editing with it; a click on a
  * header, or on another cell, ends the edit; Enter on a cell edits it; other
  * keys don't. The values are read where the program shows them: in the
  * input while editing, and in the totals the table draws.
  */
object TableSpreadsheetCheck extends harness.Example:
  def source = harness.Source.fltk("examples/table-spreadsheet.cxx")
  def run(): Unit = _root_.fltkexamples.TableSpreadsheet.main(Array.empty)

  override def selfTest(): Unit =
    val table = Find.all[fltk.Table].head
    val input = Find.all[IntInput].head
    def cell(r: Int, c: Int, ctx: TableContext = TableContext.Cell) =
      table.findCell(ctx, r, c).getOrElse(throw AssertionError(s"no cell $r,$c"))
    def click(r: Int, c: Int, ctx: TableContext = TableContext.Cell): Unit =
      val (x, y, w, h) = cell(r, c, ctx)
      Find.click(table, x + w / 2, y + h / 2)
    def key(k: Key, times: Int = 1): Unit = for _ <- 1 to times do Find.key(k)
    def typeKey(c: Char): Unit = { val _ = Find.key(Key.fromChar(c), c.toString) }
    def editing(r: Int, c: Int, value: String): Unit =
      assert(input.visible && (input.x, input.y, input.w, input.h) == cell(r, c) && input.value == value,
        s"editing $r,$c: input ${if input.visible then "at" else "hidden, at"} ${(input.x, input.y)}, '${input.value}'")
    // Texts the table draws, e.g. its totals: sums of a row (45 + 100 r at the start),
    // of a column (450 + 10 c) and of all (4950), which no cell value (0-99) can be.
    def totals(shown: Seq[String], gone: Seq[String]): Unit =
      val drawn = Find.drawnTexts(table)
      assert(shown.forall(drawn.contains) && !gone.exists(drawn.contains),
        s"totals: ${shown.filterNot(drawn.contains).mkString(",")} not drawn, ${gone.filter(drawn.contains).mkString(",")} still drawn")

    assert(table.rows == 11 && table.cols == 11 && table.colWidth(10) == 70 && table.rowHeight(10) == 25,
      s"table ${table.rows}x${table.cols}, last column ${table.colWidth(10)} wide, last row ${table.rowHeight(10)} high")
    // Fl_Table keeps its children in an internal Fl_Scroll (Fl_Table::add, FL/Fl_Table.H)
    assert(input.parent.exists(p => p.raw == table.raw || p.parent.exists(_.raw == table.raw)) &&
      !input.visible && input.maximumSize == 5,
      s"input: parent ${input.parent}, visible ${input.visible}, maximum size ${input.maximumSize}")
    // initial values c + r*10: row 2's total, column D's and all
    totals(Seq("23", "245", "480", "4950"), Nil)

    // click cell (2,3): the input appears over it, preloaded and all selected
    click(2, 3)
    editing(2, 3, "23")
    assert(Set(input.position, input.mark) == Set(0, 2), s"selected ${input.position}..${input.mark}")
    assert(table.getSelection == (2, 3, 2, 3), s"selection ${table.getSelection}")
    // type 100 and press Enter
    "100".foreach(typeKey)
    key(Key.Enter)
    assert(!input.visible, "Enter didn't end the edit")
    totals(Seq("100", "322", "557", "5027"), Seq("245", "480", "4950"))
    click(2, 3)
    editing(2, 3, "100")
    key(Key.Enter)

    // clicks on totals don't edit
    click(10, 4)
    click(4, 10)
    assert(!input.visible, "a total is edited")

    // typing '7' on cell (5,6) (reached with the arrow keys from (4,10)): starts
    // editing, the key replaces the selected text
    table.takeFocus()
    key(Key.Left, 4)
    key(Key.Down)
    assert(!input.visible && table.getSelection == (5, 6, 5, 6), s"arrows: input visible ${input.visible}, selection ${table.getSelection}")
    typeKey('7')
    editing(5, 6, "7")
    // clicking a header finishes the edit
    click(0, 2, TableContext.ColHeader)
    assert(!input.visible, "a click on a header didn't end the edit")
    totals(Seq("496", "461", "4978"), Seq("545", "510", "5027"))

    // Enter on a cell edits it; clicking another cell stores the value
    table.takeFocus()
    key(Key.Home)
    key(Key.Up, 10)
    assert(table.getSelection == (0, 0, 0, 0), s"selection ${table.getSelection}")
    assert(Find.key(Key.Enter, "\r"), "Enter on a cell wasn't used")
    editing(0, 0, "0")
    "-12".foreach(typeKey)
    click(9, 9)
    editing(9, 9, "99")
    totals(Seq("438", "4966"), Seq("450", "4978")) // column A, all
    key(Key.Enter)
    assert(!input.visible, "Enter didn't end the edit")
    totals(Seq("945", "540", "4966"), Nil) // 99 stored back: row 9 and column J as they were

    // other keys on a cell, and keys on totals, don't edit
    table.takeFocus()
    typeKey('a')
    key(Key.Down) // to the TOTAL row
    typeKey('5')
    key(Key.Up)   // back to (9,9), selected as at the end of the edit there
    assert(!input.visible && table.getSelection == (9, 9, 9, 9), s"input visible ${input.visible}, selection ${table.getSelection}")
