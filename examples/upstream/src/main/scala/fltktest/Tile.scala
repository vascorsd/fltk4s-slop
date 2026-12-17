// Ported from FLTK `test/tile.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/tile.cxx
//   Copyright 1998-2023 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/tile.cxx in its default (FLTK 1.4) mode: five panes in an
  * Fl_Tile, one of them a child window, each at least 30x30, with the
  * top-left pane as the resizable. (`rs/tile` is the same program in its
  * CLASSIC_MODE: an inner resize box instead of size ranges.)
  */
object Tile extends harness.Example:
  def source = harness.Source.fltk("test/tile.cxx")

  var window: DoubleWindow = null
  var tile: fltk.Tile      = null
  var box0, box2a, box2b, box3a, box3b: Frame = null
  var w1: DoubleWindow     = null

  private def pane(x: Int, y: Int, w: Int, h: Int, label: String, color: Int): Frame =
    val b = Frame(x, y, w, h, label)
    b.box = BoxType.DownBox
    b.color = Color.byIndex(color)
    b.labelSize = 36
    b.align = Align.Clip
    b

  def run(): Unit =
    window = DoubleWindow(300, 300, "")
    window.box = BoxType.NoBox
    window.makeResizable(true)

    tile = fltk.Tile(0, 0, 300, 300)
    // tile.init_size_range(30, 30): all children's size shall be at least
    // 30x30. cfltk has no init_size_range, so each child gets that range
    // below, once they exist (FLTK gives new children the default range).

    box0 = pane(0, 0, 150, 150, "0", 9)
    tile.resizable(box0)

    w1 = DoubleWindow(150, 0, 150, 150, "1")
    w1.box = BoxType.NoBox
    val box1 = Frame(0, 0, 150, 150, "1\nThis is a child window")
    box1.box = BoxType.DownBox
    box1.color = Color.byIndex(19)
    box1.labelSize = 18
    box1.align = Align.Clip | Align.Inside | Align.Wrap
    w1.resizable(box1)
    w1.end()

    box2a = pane(0, 150, 70, 150, "2a", 12)
    box2b = pane(70, 150, 80, 150, "2b", 13)
    box3a = pane(150, 150, 150, 70, "3a", 12)
    box3b = pane(150, 150 + 70, 150, 80, "3b", 13)

    tile.end()
    for i <- 0 until tile.childCount do tile.sizeRangeByIndex(i, 30, 30, Int.MaxValue, Int.MaxValue)
    window.end()

    w1.show()
    window.sizeRange(90, 90)
    window.show()
    App.run()

  private def panes = Seq[Widget](box0, w1, box2a, box2b, box3a, box3b)

  override def selfTest(): Unit =
    import ResizeRule.{Rect, rectOf}
    // dragging the vertical border at x=150 moves it on both rows
    tile.moveIntersection(150, 0, 180, 0)
    assert(box0.w == 180 && w1.x == 180 && w1.w == 120 && box2b.w == 110 && box3a.x == 180,
      s"box0 ${rectOf(box0)}, w1 ${rectOf(w1)}, 2b ${rectOf(box2b)}, 3a ${rectOf(box3a)}")
    assert(box2a.w == 70, s"2a ${rectOf(box2a)}")
    // ...but no pane gets narrower than 30: dragging it to 290 stops at 270
    tile.moveIntersection(180, 0, 290, 0)
    assert(box0.w == 270 && w1.w == 30 && box3b.w == 30, s"box0 ${rectOf(box0)}, w1 ${rectOf(w1)}")
    // dragging it far left keeps every pane at least 30 wide
    tile.moveIntersection(270, 0, 5, 0)
    assert(panes.forall(p => p.w >= 30 && p.h >= 30), panes.map(p => rectOf(p)).mkString(" "))
    // the same for the horizontal border at y=150
    tile.moveIntersection(0, 150, 0, 295)
    assert(panes.forall(p => p.w >= 30 && p.h >= 30), panes.map(p => rectOf(p)).mkString(" "))
    // the panes still cover the tile exactly
    assert(panes.map(p => p.w * p.h).sum == 300 * 300, panes.map(p => rectOf(p)).mkString(" "))

    // A wider window: box0 is the resizable, so it takes the extra width.
    val (before0, beforeW1) = (rectOf(box0), rectOf(w1))
    ResizeRule.resizeWindow(window, 400, 300)
    assert(tile.w == 400 && box0.w == before0.w + 100 && w1.x == beforeW1.x + 100 && w1.w == beforeW1.w,
      s"box0 ${rectOf(box0)} (was $before0), w1 ${rectOf(w1)} (was $beforeW1)")
