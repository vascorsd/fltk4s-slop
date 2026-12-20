package learn.recipes

import scala.util.Using

import fltk.*
import harness.Find

/** The arrow keys move a box. The board's `handle` hook reads the key
  * (`App.eventKey`), which cfltk can't set, so the check sees the wiring:
  * the board has the focus (and draws the box red for it), and the Center
  * button can't take it away: `Fl::focus` ignores widgets whose visible
  * focus is off (src/Fl.cxx), so the keys still reach the board after a
  * click on it.
  */
object ArrowKeys extends harness.Example:
  def source = harness.Source.recipe("recipes/ArrowKeys.scala", "I want to move something with the arrow keys")
  def run(): Unit = _root_.recipes.ArrowKeys.main(Array.empty)

  override def selfTest(): Unit =
    val board  = Find.all[CustomWidget].head
    val status = Find.all[Frame].head
    val center = Find.labelled[Button]("Center")
    def at = status.label

    assert(board.hasFocus, "the board doesn't have the keyboard focus (another program in front?)")
    assert(at == "The box is at (150, 100).", at)
    // Not checked: the arrow keys moving the box, stopping at the edges, and
    // other keys left to FLTK, as cfltk can't set event data (the key).

    assert(!center.visibleFocus, "Center would take the focus")
    assert(!center.takeFocus() && board.hasFocus, "Center took the focus")
    Find.press(center)
    assert(at == "The box is at (150, 100).", s"after Center: $at")
    assert(board.hasFocus, "the board lost the focus")

    // The box is drawn where the label says.
    Using.resource(ImageSurface(board.w, board.h)) { surf =>
      surf.draw(board)
      Using.resource(surf.image()) { img =>
        val px = img.toRgbData
        def red(x: Int, y: Int) = { val i = (y * img.dataW + x) * img.depth; (px(i) & 0xff) > 100 && (px(i + 1) & 0xff) < 60 }
        assert(red(150 + 20, 100 + 20) && !red(150 + 20, 100 - 5) && !red(10, 10), "the box isn't drawn at (150, 100)")
      }
    }
