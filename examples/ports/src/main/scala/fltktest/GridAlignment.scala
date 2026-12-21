// Ported from FLTK `test/grid_alignment.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/grid_alignment.cxx
//   Copyright 2021 by Albrecht Schlosser
//   Copyright 2022-2024 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/grid_alignment.cxx: the alignments of widgets in `Fl_Grid`
  * cells (fill, centered, in a corner, stretched one way), cells spanning
  * rows and columns, row and column weights and a row gap.
  *
  * `grid->widget()` returns the cell, and the C++ sometimes sets the
  * alignment on it afterwards (`c->align(...)`); here it is passed to
  * `setWidget`, which does the same. The `TEST_RELAYOUT` and
  * `TEST_REMOVE_NOTIFY` code is off (0) in the C++, so not ported.
  */
object GridAlignment:
  var grid: Grid = null

  def main(args: Array[String]): Unit =
    val win = DoubleWindow(440, 350, "Fl_Grid Alignment Test")
    grid = Grid(10, 10, 420, 330)
    grid.setLayout(7, 7, 8, 4) // cols, rows, margin, gap
    grid.box = BoxType.FlatBox
    grid.color = Color.White

    // add boxes (top and bottom rows)

    for col <- 0 until 7 do
      grid.setColWidth(col, 50)
      var b = Frame(0, 0, 20, 20) // variable size
      if col == 5 then
        b.setSize(4, 20)         // reduce width
        grid.setColWidth(col, 4) // new min. width
        grid.setColWeight(col, 0) // no hor. resizing
      b.box = BoxType.FlatBox
      b.color = Color.Blue
      grid.setWidget(b, 0, col)

      b = if col == 5 then Frame(0, 0, 4, 20) else Frame(0, 0, 20, 20) // variable size
      b.box = BoxType.FlatBox
      b.color = Color.Red
      grid.setWidget(b, 6, col)

    // add boxes (left and right columns)

    grid.setRowHeight(0, 40)
    grid.setRowHeight(6, 40)

    for row <- 1 until 6 do
      grid.setRowHeight(row, 40)
      var b = Frame(0, 0, 20, 20) // fixed size, see alignment below
      b.box = BoxType.FlatBox
      b.color = Color.Red
      row match
        case 1 => grid.setWidget(b, row, 0, GridAlign.Fill)
        case 2 => grid.setWidget(b, row, 0, GridAlign.Center)
        case 3 => grid.setWidget(b, row, 0, GridAlign.BottomRight)
        case 4 => grid.setWidget(b, row, 0, GridAlign.BottomRight)
        case 5 => grid.setWidget(b, row, 0, GridAlign.TopRight)
        case _ => ()

      b = Frame(0, 0, 20, 20)
      b.box = BoxType.FlatBox
      b.color = Color.Green
      grid.setWidget(b, row, 6, GridAlign.Center)

    // two more boxes to demonstrate widget alignment inside the cell

    for row <- 4 until 6 do
      val b = Frame(0, 0, 20, 20) // fixed size, see alignment below
      b.box = BoxType.FlatBox
      b.color = Color.Magenta
      // default alignment: FL_GRID_FILL; then c->align(...), which uses the widget size
      grid.setWidget(b, row, 1, if row == 4 then GridAlign.BottomLeft else GridAlign.TopLeft)

    // one vertical box (line), spanning 5 rows

    var b = Frame(0, 0, 2, 2) // extends vertically
    b.box = BoxType.FlatBox
    b.color = Color.Black
    grid.setWidget(b, 1 until 6, 5 until 6, GridAlign.Vertical | GridAlign.Right)

    // add a textbox with label or title, spanning 5 cells, centered

    b = Frame(0, 0, 1, 1) // variable size
    b.label = "Hello, Fl_Grid !"
    b.labelFont = Font.HelveticaBoldItalic // FL_BOLD + FL_ITALIC
    b.labelSize = 30
    b.labelType = LabelType.Shadow
    grid.setWidget(b, 1 until 2, 1 until 6) // rowspan = 1, colspan = 5

    // add a footer textbox, spanning 3 cells, right aligned

    b = Frame(0, 0, 1, 10) // variable size
    b.label = "FLTK/test/grid_alignment.cxx"
    b.labelFont = Font.Courier
    b.labelSize = 11
    b.align = Align.Inside | Align.Right
    grid.setWidget(b, 5 until 6, 2 until 5, GridAlign.Horizontal | GridAlign.Bottom)

    // input widgets with fixed size and alignment inside the cell

    val i1 = Input(0, 0, 100, 30, "Username:")
    grid.setWidget(i1, 2 until 3, 3 until 5, GridAlign.Horizontal) // widget alignment in cell

    val i2 = Input(0, 0, 100, 30, "Password:")
    grid.setWidget(i2, 3 until 4, 3 until 5, GridAlign.Horizontal) // widget alignment in cell

    // the login button spans 2 columns

    val bt = fltk.Button(0, 0, 10, 30, "Login")
    grid.setWidget(bt, 4 until 5, 3 until 5, GridAlign.Horizontal)

    grid.setRowWeight(1, 90)
    grid.setRowWeight(2, 0)
    grid.setRowWeight(3, 0)
    grid.setRowWeight(4, 0)

    grid.setColWeight(0, 30)
    grid.setColWeight(4, 90)

    grid.setRowGap(5, 12)

    grid.end()
    grid.layout()
    grid.debug(0)
    // grid.showGrid(true) // enable to display grid helper lines
    win.end()
    win.resizable(grid)
    win.sizeRange(440, 350)
    win.show()

    App.run()
    grid.clearLayout()
    win.delete()
