package rs

import fltk.*
import harness.Find

/** Checks [[Spreadsheet]] from outside: the 28x26 table with its headers,
  * and the editing input, hidden until a cell is clicked.
  */
object SpreadsheetCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/spreadsheet.rs")
  def run(): Unit = _root_.rs.Spreadsheet.main(Array.empty)

  override def selfTest(): Unit =
    val t   = Find.all[fltk.Table].head
    val inp = Find.all[Input].head
    assert(!inp.visible, "input shown before a click")
    assert(t.rows == 28 && t.cols == 26 && t.colWidth(25) == 80, s"table ${t.rows}x${t.cols}, last column ${t.colWidth(25)} wide")
    assert(t.rowHeader && t.colHeader && t.rowResize && t.colResize, "headers or resizing off")
    // the headers drawCell draws: column letters, row numbers from 1
    val drawn = Find.drawnTexts(t)
    assert(Seq("A", "B", "1", "2").forall(drawn.contains), s"headers drawn: $drawn")
    // Not checked: a click moving the input over the cell, and Enter storing
    // its text (the table's Released and the window's KeyDown handlers):
    // cfltk can't set event data (mouse position, key).
