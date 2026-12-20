package rs

import fltk.*
import harness.Find

/** Checks [[Spreadsheet]] from outside, with real mouse and keys: a click on
  * a cell moves the input over it, typing and Enter store the text in the
  * cell, and a second Enter (no cell being edited) leaves the cell alone.
  */
object SpreadsheetCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/spreadsheet.rs")
  def run(): Unit = _root_.rs.Spreadsheet.main(Array.empty)

  override def selfTest(): Unit =
    val t   = Find.all[fltk.Table].head
    val inp = Find.all[Input].head
    assert(!inp.visible, "input shown before a click")

    // A click on cell (2, 3). The input goes where drawCell last saw the
    // selected cell, so the table is drawn between push and release, as it
    // would be between a user's push and release.
    val Some((x, y, w, h)) = t.findCell(TableContext.Cell, 2, 3): @unchecked
    Find.mouse(Event.Push, t, x + w / 2, y + h / 2)
    App.flush()
    Find.mouse(Event.Released, t, x + w / 2, y + h / 2)
    assert(t.isSelected(2, 3), "the click didn't select the cell")
    assert(inp.visible && (inp.x, inp.y, inp.w, inp.h) == (x, y, w, h), s"input at ${(inp.x, inp.y, inp.w, inp.h)}, cell at ${(x, y, w, h)}")
    assert(App.focus.contains(inp), s"focus on ${App.focus}")

    Find.typeText("42")
    Find.key(Key.Enter)
    assert(!inp.visible && inp.value == "", s"input visible=${inp.visible} value '${inp.value}' after Enter")
    assert(Find.drawnTexts(t).contains("42"), s"the cell doesn't show 42: ${Find.drawnTexts(t)}")

    // Enter again, with the input hidden, while the table has the focus: the
    // window's key handler sees it, and the cell keeps its value
    assert(t.takeFocus(), "the table didn't take the focus")
    Find.key(Key.Enter)
    assert(Find.drawnTexts(t).contains("42"), s"the cell lost 42 after a second Enter: ${Find.drawnTexts(t)}")
