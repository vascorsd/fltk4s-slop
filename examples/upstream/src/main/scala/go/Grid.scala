// Ported from go-fltk `examples/grid/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/grid/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/upstream/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package go

import fltk.*

/** go-fltk examples/grid (MIT, Piotr Wieczorek): five buttons in a 3x3 Grid. */
object Grid extends harness.Example:
  def source = harness.Source.goFltk("examples/grid/main.go")

  private var grid: fltk.Grid       = null
  private var buttons: Seq[Button] = Nil

  def run(): Unit =
    val win = Window(320, 180, "")
    grid = fltk.Grid(0, 0, win.w, win.h)
    grid.setLayout(3, 3, 10, 10)
    grid.color = Color.White
    buttons = Seq("New", "Options", "About", "Help", "Quit").map(l => Button(0, 0, 0, 0, l))
    val cells = Seq((0, 0), (0, 2), (1, 1), (2, 0), (2, 2))
    buttons.zip(cells).foreach { case (b, (r, c)) => grid.setWidget(b, r, c, GridAlign.Fill) }
    grid.showGrid(false)
    grid.end()
    win.end()
    win.resizable(grid)
    win.show()
    App.run()

  override def selfTest(): Unit =
    val Seq(b0, b1, b2, b3, b4) = buttons: @unchecked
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
