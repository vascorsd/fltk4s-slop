package rs

import fltk.*
import harness.Find

/** Checks [[Tile]] from outside: moving the vertical border at x = 150 (what
  * dragging it does) resizes the panes on both sides, the child window
  * included.
  */
object TileCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/tile.rs")
  def run(): Unit = _root_.rs.Tile.main(Array.empty)

  override def selfTest(): Unit =
    val tile  = Find.all[fltk.Tile].head
    val box0  = Find.labelled[Frame]("0")
    val box2a = Find.labelled[Frame]("2a")
    val box2b = Find.labelled[Frame]("2b")
    val w1    = Find.labelled[Window]("1")
    tile.moveIntersection(150, 0, 180, 0)
    assert(box0.w == 180 && box2b.w == 110 && w1.x == 180 && w1.w == 120,
      s"box0 w=${box0.w}, 2b w=${box2b.w}, w1 x=${w1.x} w=${w1.w}")
    assert(box2a.w == 70, s"2a w=${box2a.w}")
