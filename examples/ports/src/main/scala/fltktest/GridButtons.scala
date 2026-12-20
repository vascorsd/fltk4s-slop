// Ported from FLTK `test/grid_buttons.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/grid_buttons.cxx
//   Copyright 2021 by Albrecht Schlosser
//   Copyright 2022-2023 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/grid_buttons.cxx: a row of five buttons spaced out with an
  * `Fl_Grid` ([New] [Options] <gap> [About] [Help] <gap> [Quit]): only the
  * two empty columns grow when the window is resized.
  */
object GridButtons:
  // Q: How to achieve a spaced out layout?
  // https://groups.google.com/g/fltkgeneral/c/haet7hOQR0g
  // A: We use an Fl_Grid with 1 x 7 cells (5 buttons) as requested:
  // [New] [Options] <gap> [About] [Help] <gap> [Quit]

  def main(args: Array[String]): Unit =
    val win = DoubleWindow(460, 200, "Fl_Grid Row with 5 Buttons")
    val grid = Grid(0, 0, win.w, 50)
    grid.setLayout(1, 7, 10, 10)

    // create the buttons
    val b0 = fltk.Button(0, 0, 80, 30, "New")
    val b1 = fltk.Button(0, 0, 80, 30, "Options")
    val b3 = fltk.Button(0, 0, 80, 30, "About")
    val b4 = fltk.Button(0, 0, 80, 30, "Help")
    val b6 = fltk.Button(0, 0, 80, 30, "Quit")

    grid.end()

    // assign buttons to grid positions
    grid.setWidget(b0, 0, 0)
    grid.setWidget(b1, 0, 1); grid.setColGap(1, 0)
    grid.setWidget(b3, 0, 3)
    grid.setWidget(b4, 0, 4); grid.setColGap(4, 0)
    grid.setWidget(b6, 0, 6)

    // set column weights for resizing (only empty columns resize)
    val weight = Seq(0, 0, 50, 0, 0, 50, 0)
    weight.zipWithIndex.foreach((wt, c) => grid.setColWeight(c, wt))

    grid.end()
    // grid.showGrid(true) // enable to display grid helper lines

    // add content ...
    val g1 = Group(0, 50, win.w, win.h - 50)
    // add more widgets ...

    win.end()
    win.resizable(g1)
    win.sizeRange(win.w, 100)
    win.show()
    App.run()
    win.delete() // not necessary but useful to test for memory leaks
