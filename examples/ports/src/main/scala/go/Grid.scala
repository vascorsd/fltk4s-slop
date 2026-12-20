// Ported from go-fltk `examples/grid/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/grid/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/ports/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package go

import fltk.*

/** go-fltk examples/grid (MIT, Piotr Wieczorek): five buttons in a 3x3 Grid. */
object Grid:
  def main(args: Array[String]): Unit =
    val win  = Window(320, 180, "")
    val grid = fltk.Grid(0, 0, win.w, win.h)
    grid.setLayout(3, 3, 10, 10)
    grid.color = Color.White
    val buttons = Seq("New", "Options", "About", "Help", "Quit").map(l => Button(0, 0, 0, 0, l))
    val cells   = Seq((0, 0), (0, 2), (1, 1), (2, 0), (2, 2))
    buttons.zip(cells).foreach { case (b, (r, c)) => grid.setWidget(b, r, c, GridAlign.Fill) }
    grid.showGrid(false)
    grid.end()
    win.end()
    win.resizable(grid)
    win.show()
    App.run()
