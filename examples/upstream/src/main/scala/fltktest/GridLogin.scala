// Ported from FLTK `test/grid_login.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/grid_login.cxx
//   Copyright 2021 by Albrecht Schlosser
//   Copyright 2022-2023 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/grid_login.cxx: the same login form as fltktest/flex_login,
  * laid out with one 6x6 `Fl_Grid` (cells spanning rows/columns, per-row and
  * per-column gaps and weights).
  */
object GridLogin extends harness.Example:
  def source = harness.Source.fltk("test/grid_login.cxx")

  private var win: DoubleWindow = null
  private var grid: Grid        = null
  private var ibox: Frame       = null
  private var title: Frame      = null
  private var i1: Input         = null
  private var i2: Input         = null
  private var btr: fltk.Button  = null
  private var btl: fltk.Button  = null

  def run(): Unit =
    win = DoubleWindow(480, 200, "Fl_Grid \"Login\" Layout")

    // Fl_Grid of 6 x 6 cells, margin 2 and gap 2
    grid = Grid(5, 5, 470, 190)
    grid.setLayout(6, 6, 2, 2) // 6 rows, 6 columns, margin 2, gap 2

    // image (150x200) in left column
    ibox = Frame(0, 0, 150, 200, "Image")
    ibox.box = BoxType.BorderBox
    ibox.color = Color.rgb(0, 200, 0)
    grid.setWidget(ibox, 1 until 5, 1 until 2, GridAlign.Center)

    // the title spans 2 columns (3 - 4)
    title = Frame(0, 0, 200, 60)
    title.label = "Welcome to Fl_Grid"
    title.align = Align.Center
    title.labelFont = Font.HelveticaBoldItalic // FL_BOLD + FL_ITALIC
    title.labelSize = 16
    grid.setWidget(title, 1 until 2, 3 until 5, GridAlign.Horizontal | GridAlign.Center)

    grid.setColWidth(2, 90) // placeholder for labels

    // input widgets with fixed height and horizontal stretching
    i1 = Input(0, 0, 150, 30, "Username:")
    grid.setWidget(i1, 2 until 3, 3 until 5, GridAlign.Horizontal)
    grid.setRowGap(2, 10) // gap below username

    i2 = Input(0, 0, 150, 30, "Password:")
    grid.setWidget(i2, 3 until 4, 3 until 5, GridAlign.Horizontal)
    grid.setRowGap(3, 10) // gap below password

    // register and login buttons
    btr = fltk.Button(0, 0, 80, 30, "Register")
    grid.setWidget(btr, 4 until 5, 3 until 4, GridAlign.Horizontal)
    grid.setColGap(3, 20) // gap right of the register button

    btl = fltk.Button(0, 0, 80, 30, "Login")
    grid.setWidget(btl, 4 until 5, 4 until 5, GridAlign.Horizontal)

    // set column and row weights for resizing behavior (optional)
    val cw = Seq(20, 0, 0, 10, 10, 20) // column weights
    val rw = Seq(10, 0, 0, 0, 0, 10)   // row weights
    cw.zipWithIndex.foreach((wt, c) => grid.setColWeight(c, wt))
    rw.zipWithIndex.foreach((wt, r) => grid.setRowWeight(r, wt))

    grid.end()
    grid.layout()
    // grid.debug(1)
    // grid.showGrid(true) // enable to display grid helper lines
    win.end()

    grid.color = Color.rgb(250, 250, 250)
    win.color = Color.rgb(250, 250, 250)
    win.resizable(grid)
    win.resize(0, 0, 600, 300) // same size as flex_login
    win.sizeRange(550, 250)
    win.show()
    App.run()
    win.delete() // not necessary but useful to test for memory leaks

  override def selfTest(): Unit =
    def check(w: Int, h: Int): Unit =
      win.resize(win.x, win.y, w, h)
      grid.layout()
      assert(grid.w == w - 10 && grid.h == h - 10, s"grid ${grid.w}x${grid.h}")
      // centered in its cells, the image keeps its size
      assert(ibox.w == 150 && ibox.h == 200, s"image ${ibox.w}x${ibox.h}")
      // title, inputs and buttons fill columns 3-4 horizontally, keeping their height
      assert(title.h == 60 && i1.h == 30 && i2.h == 30 && btr.h == 30)
      assert(title.x == i1.x && title.w == i1.w && i2.x == i1.x && i2.w == i1.w, s"title ${title.x},${title.w} input ${i1.x},${i1.w}")
      assert(btr.x == i1.x && btl.x + btl.w == i1.x + i1.w, s"buttons ${btr.x} ${btl.x + btl.w}")
      assert(btl.x - (btr.x + btr.w) == 20, s"gap between the buttons: ${btl.x - btr.x - btr.w}")
      assert(i2.y - (i1.y + i1.h) == 10 && btr.y - (i2.y + i2.h) == 10, "10 px row gaps")
      // the labels' column (2) is 90 wide: between the image and the inputs
      assert(i1.x - (ibox.x + 150) >= 90, s"label column: ${i1.x - ibox.x - 150}")
    check(600, 300)
    val wide = i1.w
    check(800, 400)
    assert(i1.w > wide, "inputs don't stretch with the window")
    check(600, 300)
