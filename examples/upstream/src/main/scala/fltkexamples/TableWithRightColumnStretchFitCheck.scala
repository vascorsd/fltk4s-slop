package fltkexamples

import fltk.*
import harness.Find

/** Checks [[TableWithRightColumnStretchFit]] from outside: the right column
  * ends at the table's right edge, with no horizontal scrollbar, as "+ Row"
  * brings the vertical scrollbar, "- Row" takes it away (down to no rows) and
  * the window grows.
  */
object TableWithRightColumnStretchFitCheck extends harness.Example:
  def source = harness.Source.fltk("examples/table-with-right-column-stretch-fit.cxx")
  def run(): Unit = _root_.fltkexamples.TableWithRightColumnStretchFit.main(Array.empty)

  override def selfTest(): Unit =
    val win   = Find.window
    val table = Find.all[fltk.Table].head
    val more  = Find.labelled[Button]("+ Row")
    val less  = Find.labelled[Button]("- Row")

    /* The right column ends at `edge` and no horizontal scrollbar shows. The
     * edges are worked out by hand: the table's x + w less 1 px of its thin
     * down frame, less the 16 px vertical scrollbar if shown.
     */
    def checkFit(when: String, edge: Int): Unit =
      val Some((x, _, w, _)) = table.findCell(TableContext.Cell, 0, 1): @unchecked
      assert(x + w == edge, s"$when: right column ends at ${x + w}, expected $edge")
      assert(!table.hscrollbar.visible, s"$when: horizontal scrollbar shows")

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
