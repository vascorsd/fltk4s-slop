// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** Two panes side by side with a border you can drag to share the space
  * between them (a Tile). Neither pane can be dragged narrower than 120 px,
  * and when the window is resized only the right pane changes width.
  */
object SplitPanes:
  def main(args: Array[String]): Unit =
    val window = Window(520, 300, "Split panes")
    // A Tile's children must cover it exactly: no gaps, no overlaps.
    val tile  = Tile(0, 0, 520, 300)
    val left  = HoldBrowser(0, 0, 180, 300)
    val right = Frame(180, 0, 340, 300, "Drag the border on the left of this pane")
    right.box = BoxType.DownBox
    right.color = Color.Background2
    right.align = Align.Inside | Align.Wrap
    tile.end()
    window.end()

    // Minimum sizes, so a pane can't be dragged away to nothing
    // (maximum width and height: no limit)
    for pane <- List(left, right) do tile.sizeRangeByChild(pane, 120, 50, Int.MaxValue, Int.MaxValue)
    tile.resizable(right)   // takes the change when the window is resized
    window.resizable(tile)
    window.sizeRange(300, 150)

    for folder <- List("Inbox", "Drafts", "Sent", "Archive", "Trash") do left.add(folder)
    left.setCallback { b =>
      b.selectedText.foreach(f => right.label = s"$f: no messages")
    }

    window.show()
    App.run()
