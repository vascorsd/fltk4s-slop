package learn.recipes

import fltk.*
import harness.Find

/** Two panes with a draggable border between them (a Tile in size-range
  * mode). Moves the border as a drag does (`Fl_Tile::move_intersection`,
  * src/Fl_Tile.cxx: in size-range mode no child gets narrower than its
  * minimum) and resizes the tile as a window resize does (`Fl_Tile::resize`:
  * the resizable child changes first).
  */
object SplitPanes extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/SplitPanes.scala",
    "I want two panes with a border I can drag between them",
    harness.Ref("TkDocs: paned windows", "https://tkdocs.com/tutorial/complex.html"),
    harness.Ref("Fl_Tile (FLTK 1.4)", "https://www.fltk.org/doc-1.4/classFl__Tile.html"),
  )
  def run(): Unit = _root_.recipes.SplitPanes.main(Array.empty)

  override def selfTest(): Unit =
    val tile  = Find.all[Tile].head
    val left  = Find.all[HoldBrowser].head
    val right = Find.all[Frame].head
    def widths = (left.w, right.w)
    def check(l: Int, what: String): Unit =
      assert(left.x == 0 && left.w == l && right.x == l && right.x + right.w == tile.w, s"$what: $widths")
    check(180, "at start")

    tile.moveIntersection(180, 0, 300, 0) // y 0: the border is only moved sideways
    check(300, "dragged to 300")
    tile.moveIntersection(300, 0, 500, 0) // the right pane can't get narrower than 120
    check(400, "dragged to 500")
    tile.moveIntersection(400, 0, 10, 0)  // nor the left one
    check(120, "dragged to 10")
    tile.moveIntersection(120, 0, 200, 0)
    check(200, "dragged to 200")

    // A wider window: only the right pane (the tile's resizable) grows.
    tile.resize(0, 0, tile.w + 100, tile.h)
    check(200, "tile 100 px wider")
    assert(right.w == 420, s"right pane ${right.w} wide")
    tile.resize(0, 0, tile.w - 100, tile.h)
    check(200, "tile back to its width")

    // Picking a folder shows it in the right pane.
    assert(left.size == 5, s"${left.size} folders")
    left.select(2)
    left.doCallback()
    assert(right.label == "Drafts: no messages", right.label)
