package go

import fltk.*
import harness.Find

/** Checks [[Grid]] from outside: the buttons sit in their cells (margin 10,
  * gap 10), and the grid refuses a cell outside its layout.
  */
object GridCheck extends harness.Example:
  def source = harness.Source.goFltk("examples/grid/main.go")
  def run(): Unit = _root_.go.Grid.main(Array.empty)

  override def selfTest(): Unit =
    val grid = Find.all[fltk.Grid].head
    val List(b0, b1, b2, b3, b4) = List("New", "Options", "About", "Help", "Quit").map(Find.labelled[Button](_)): @unchecked
    // Margin 10, gap 10: three columns sharing 320 - 20 - 20 px.
    assert(b0.x == 10 && b0.y == 10, s"New at ${b0.x},${b0.y}")
    assert(b1.y == b0.y && b1.x > b2.x && b2.x > b0.x, "columns out of order")
    assert(b3.x == b0.x && b4.x == b1.x && b4.y == b3.y && b3.y > b2.y && b2.y > b0.y, "rows out of order")
    assert(b0.w + b2.w + b4.w == 280 && b4.x + b4.w == 310, s"widths ${b0.w}/${b2.w}, right edge ${b4.x + b4.w}")
    val other = Group.unparented(Button(0, 0, 10, 10, "x"))
    try
      grid.setWidget(other, 5, 5)
      throw AssertionError("setWidget outside the layout should throw")
    catch case _: IllegalArgumentException => ()
    finally other.delete() // no parent: nothing else frees it
