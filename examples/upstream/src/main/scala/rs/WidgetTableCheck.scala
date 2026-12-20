package rs

import fltk.*
import harness.Find

/** Checks [[WidgetTable]] from outside: 25 buttons, each on its cell and
  * labelled row + col, children of the table.
  */
object WidgetTableCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/widget_table.rs")
  def run(): Unit = _root_.rs.WidgetTable.main(Array.empty)

  override def selfTest(): Unit =
    val table = Find.all[fltk.Table].head
    assert(table.childCount == 25, s"${table.childCount} children")
    val b = table.child(1 * 5 + 2).get
    assert(b.label == "3", s"label '${b.label}'")
    val Some((x, y, w, h)) = table.findCell(TableContext.Cell, 1, 2): @unchecked
    assert((b.x, b.y, b.w, b.h) == (x, y, w, h), s"button at ${(b.x, b.y, b.w, b.h)}, cell at ${(x, y, w, h)}")
    assert(table.scroll.isDefined, "no internal scroll")
