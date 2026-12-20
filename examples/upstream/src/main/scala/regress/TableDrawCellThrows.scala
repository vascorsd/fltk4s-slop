package regress

import fltk.*

/** An exception thrown by a `drawCell` hook happens inside FLTK's C++
  * `Fl_Table::draw`: unwinding through C++ frames is undefined behaviour
  * (fltk-rs wraps its shim in `catch_unwind`). The trampoline must catch it,
  * report it to `App.onError` and let FLTK finish drawing the other cells.
  * Same for the tree's `drawItemContent` hook.
  */
object TableDrawCellThrows extends harness.Example:
  def source = harness.Source.regression(
    "drawCell/drawItemContent hooks throwing",
    harness.Ref("fltk-rs draw_cell shim wraps the closure in catch_unwind", harness.Project.FltkRs.url("fltk/src/macros/table.rs#L394-L411")),
    harness.Ref("fltk-rs draw_item_content shim, same", harness.Project.FltkRs.url("fltk/src/tree.rs#L1195-L1205")),
    harness.Ref("our trampolines' guard", "modules/fltk-core/src/main/scala/fltk/Callbacks.scala"),
  )

  private var table: Table = null
  private var tree: Tree   = null
  private var cellsDrawn   = 0
  private var itemDraws    = 0
  private var armed        = false // throw only while selfTest watches

  def run(): Unit =
    val win = Window(100, 100, 400, 300, "throwing hooks")
    table = Table(10, 10, 380, 140)
    table.rows = 3
    table.cols = 3
    table.end()
    table.drawCell { (_, ctx, r, c, x, y, w, h) =>
      if ctx == TableContext.Cell then
        if armed && r == 1 && c == 1 then throw IllegalStateException("boom in cell 1,1")
        if armed then cellsDrawn += 1
        Draw.rectWithColor(x, y, w, h, Color.Black)
    }
    tree = Tree(10, 160, 380, 130)
    val it = TreeItem(tree, "custom")
    it.drawItemContent { (i, render) =>
      if armed then itemDraws += 1
      if armed && render then throw IllegalStateException("boom in item")
      i.labelX + i.labelW
    }
    tree.addItem("custom", it)
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    val savedHandler = App.onError
    var caught       = List.empty[Throwable]
    val expected     = Set("boom in cell 1,1", "boom in item")
    // Keep the expected errors; anything else goes to the usual handler and,
    // still counted in App.errorCount, fails the run.
    App.onError = t => if expected(t.getMessage) then caught ::= t else savedHandler(t)
    armed = true
    try
      table.redraw(); tree.redraw()
      App.flush()
      assert(caught.exists(_.getMessage == "boom in cell 1,1"), s"cell error not reported: $caught")
      assert(caught.exists(_.getMessage == "boom in item"), s"item error not reported: $caught")
      assert(cellsDrawn >= 8, s"the other cells must still be drawn: $cellsDrawn")
      assert(itemDraws > 0)
    finally
      armed = false
      App.onError = savedHandler
      App.errorCount -= caught.length // these errors were expected
    // a non-derived item can't have the hook
    val plain = tree.add("plain").get
    val refused = try { plain.drawItemContent((_, _) => 0); false } catch case _: UnsupportedOperationException => true
    assert(refused, "drawItemContent on a plain item must be refused")
