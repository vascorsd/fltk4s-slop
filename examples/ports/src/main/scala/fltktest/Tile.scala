// Ported from FLTK `test/tile.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/tile.cxx
//   Copyright 1998-2023 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/tile.cxx in its default (FLTK 1.4) mode: five panes in an
  * Fl_Tile, one of them a child window, each at least 30x30, with the
  * top-left pane as the resizable. (`rs/tile` is the same program in its
  * CLASSIC_MODE: an inner resize box instead of size ranges.)
  */
object Tile:
  private def pane(x: Int, y: Int, w: Int, h: Int, label: String, color: Int): Frame =
    val b = Frame(x, y, w, h, label)
    b.box = BoxType.DownBox
    b.color = Color.byIndex(color)
    b.labelSize = 36
    b.align = Align.Clip
    b

  def main(args: Array[String]): Unit =
    val window = DoubleWindow(300, 300, "")
    window.box = BoxType.NoBox
    window.makeResizable(true)

    val tile = fltk.Tile(0, 0, 300, 300)
    // tile.init_size_range(30, 30): all children's size shall be at least
    // 30x30. cfltk has no init_size_range, so each child gets that range
    // below, once they exist (FLTK gives new children the default range).

    val box0 = pane(0, 0, 150, 150, "0", 9)
    tile.resizable(box0)

    val w1 = DoubleWindow(150, 0, 150, 150, "1")
    w1.box = BoxType.NoBox
    val box1 = Frame(0, 0, 150, 150, "1\nThis is a child window")
    box1.box = BoxType.DownBox
    box1.color = Color.byIndex(19)
    box1.labelSize = 18
    box1.align = Align.Clip | Align.Inside | Align.Wrap
    w1.resizable(box1)
    w1.end()

    pane(0, 150, 70, 150, "2a", 12)
    pane(70, 150, 80, 150, "2b", 13)
    pane(150, 150, 150, 70, "3a", 12)
    pane(150, 150 + 70, 150, 80, "3b", 13)

    tile.end()
    for i <- 0 until tile.childCount do tile.sizeRangeByIndex(i, 30, 30)
    window.end()

    w1.show()
    window.sizeRange(90, 90)
    window.show()
    App.run()
