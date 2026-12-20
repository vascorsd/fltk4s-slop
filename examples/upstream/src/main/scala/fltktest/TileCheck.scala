package fltktest

import fltk.*
import harness.Find

/** Checks [[Tile]] from outside: dragging a border moves it along both
  * panes it separates, no pane gets smaller than 30x30, the panes keep
  * covering the tile, and a wider window widens the top-left pane.
  */
object TileCheck extends harness.Example:
  def source = harness.Source.fltk("test/tile.cxx")
  def run(): Unit = _root_.fltktest.Tile.main(Array.empty)

  override def selfTest(): Unit =
    import ResizeRule.rectOf
    val tile  = Find.all[fltk.Tile].head
    val panes = tile.children
    val Seq(box0, w1, box2a, box2b, box3a, box3b) = panes: @unchecked
    assert(panes.map(_.label) == Seq("0", "1", "2a", "2b", "3a", "3b") && w1.isInstanceOf[DoubleWindow],
      s"panes ${panes.map(_.label)}")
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
    ResizeRule.resizeWindow(tile.topWindow.get, 400, 300)
    assert(tile.w == 400 && box0.w == before0.w + 100 && w1.x == beforeW1.x + 100 && w1.w == beforeW1.w,
      s"box0 ${rectOf(box0)} (was $before0), w1 ${rectOf(w1)} (was $beforeW1)")
