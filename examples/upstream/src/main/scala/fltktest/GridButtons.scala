// Ported from FLTK `test/grid_buttons.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/grid_buttons.cxx
//   Copyright 2021 by Albrecht Schlosser
//   Copyright 2022-2023 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/grid_buttons.cxx: a row of five buttons spaced out with an
  * `Fl_Grid` ([New] [Options] <gap> [About] [Help] <gap> [Quit]): only the
  * two empty columns grow when the window is resized.
  */
object GridButtons extends harness.Example:
  def source = harness.Source.fltk("test/grid_buttons.cxx")

  // Q: How to achieve a spaced out layout?
  // https://groups.google.com/g/fltkgeneral/c/haet7hOQR0g
  // A: We use an Fl_Grid with 1 x 7 cells (5 buttons) as requested:
  // [New] [Options] <gap> [About] [Help] <gap> [Quit]

  private var win: DoubleWindow = null
  private var grid: Grid        = null
  private var bs: Seq[fltk.Button] = Nil

  def run(): Unit =
    win = DoubleWindow(460, 200, "Fl_Grid Row with 5 Buttons")
    grid = Grid(0, 0, win.w, 50)
    grid.setLayout(1, 7, 10, 10)

    // create the buttons
    val b0 = fltk.Button(0, 0, 80, 30, "New")
    val b1 = fltk.Button(0, 0, 80, 30, "Options")
    val b3 = fltk.Button(0, 0, 80, 30, "About")
    val b4 = fltk.Button(0, 0, 80, 30, "Help")
    val b6 = fltk.Button(0, 0, 80, 30, "Quit")
    bs = Seq(b0, b1, b3, b4, b6)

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

  override def selfTest(): Unit =
    val Seq(b0, b1, b3, b4, b6) = bs: @unchecked
    def gaps(w: Int): (Int, Int) =
      win.resize(win.x, win.y, w, 200)
      grid.layout()
      assert(bs.forall(b => b.w == 80 && b.h == 30), "buttons keep their size")
      assert(b0.x == 10 && b6.x + 80 == w - 10, s"margins: ${b0.x}, ${w - b6.x - 80}")
      assert(b1.x == b0.x + 90 && b4.x == b3.x + 90, "buttons in pairs, 10 px apart")
      // the empty columns 2 and 5 (each followed by a 10 px gap) take the rest
      (b3.x - 10 - (b1.x + 80), b6.x - 10 - (b4.x + 80))
    val (g2, g5) = gaps(460)
    assert(math.abs(g2 - g5) <= 1, s"empty columns $g2 and $g5")
    val (h2, h5) = gaps(660)
    assert(math.abs(h2 - h5) <= 1 && h2 + h5 == g2 + g5 + 200, s"after resize: $h2 and $h5")
    gaps(460)
