// Ported from fltk-rs `fltk/examples/widget_table.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/widget_table.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/widget_table.rs: TableExt.findCell places buttons on the
  * cells, using the table as a group.
  */
object WidgetTable extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/widget_table.rs")

  private var table: fltk.Table = null

  def run(): Unit =
    val win = Window().withSize(500, 400)
    table = fltk.Table().withSize(400, 130).centerOfParent()
    table.box = BoxType.NoBox
    table.scrollbarSize = -1
    table.rows = 5
    table.cols = 5
    for i <- 0 until 5; j <- 0 until 5 do
      table.findCell(TableContext.Cell, i, j).foreach { (x, y, w, h) =>
        Button(x, y, w, h).withLabel((i + j).toString)
      }
    table.end()
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    assert(table.childCount == 25, s"${table.childCount} children")
    val b = table.child(1 * 5 + 2).get
    assert(b.label == "3", s"label '${b.label}'")
    val Some((x, y, w, h)) = table.findCell(TableContext.Cell, 1, 2): @unchecked
    assert((b.x, b.y, b.w, b.h) == (x, y, w, h), s"button at ${(b.x, b.y, b.w, b.h)}, cell at ${(x, y, w, h)}")
    assert(table.scroll.isDefined, "no internal scroll")
