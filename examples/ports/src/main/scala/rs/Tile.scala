// Ported from fltk-rs `fltk/examples/tile.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/tile.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/ports/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/tile.rs (FLTK's test/tile.cxx): resizable panes, one of
  * them a child window, with a resize box keeping borders away from the edges.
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
    val window = Window().withSize(300, 300)
    window.box = BoxType.NoBox
    window.makeResizable(true)

    val (dx, dy) = (20, 20)
    val tile = fltk.Tile.defaultFill()
    val r = Frame(tile.x + dx, tile.y + dy, tile.w - 2 * dx, tile.h - 2 * dy)
    tile.resizable(r)

    pane(0, 0, 150, 150, "0", 9)

    val w1 = Window(150, 0, 150, 150, "1")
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
    window.end()
    w1.show()
    window.show()
    App.run()
