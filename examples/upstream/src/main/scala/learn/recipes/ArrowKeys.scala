package learn.recipes

import scala.util.Using

import fltk.*
import harness.Find

/** The arrow keys move a box: key presses go through FLTK's dispatch to the
  * focused widget. A click on the button runs it without taking the focus:
  * `Fl::focus` ignores widgets whose visible focus is off (src/Fl.cxx), so
  * the keys still reach the board afterwards.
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
    assert(Find.key(Key.Right) && Find.key(Key.Right) && Find.key(Key.Down), "an arrow key wasn't used")
    assert(at == "The box is at (190, 120).", at)
    for _ <- 1 to 10 do Find.key(Key.Left)
    assert(at == "The box is at (0, 120).", s"past the left edge: $at")
    assert(!Find.key(Key.F1), "F1 was used: other keys must be left to FLTK")

    Find.click(center, center.x + 10, center.y + 10)
    assert(at == "The box is at (150, 100).", s"after Center: $at")
    assert(board.hasFocus, "the button took the focus")
    assert(Find.key(Key.Up), "Up not used after the click")
    assert(at == "The box is at (150, 80).", at)

    // The box is drawn where the label says.
    Using.resource(ImageSurface(board.w, board.h)) { surf =>
      surf.draw(board)
      Using.resource(surf.image()) { img =>
        val px = img.toRgbData
        def red(x: Int, y: Int) = { val i = (y * img.dataW + x) * img.depth; (px(i) & 0xff) > 100 && (px(i + 1) & 0xff) < 60 }
        assert(red(150 + 20, 80 + 20) && !red(150 + 20, 80 - 5) && !red(10, 10), "the box isn't drawn at (150, 80)")
      }
    }
