package learn.recipes

import scala.util.Using

import fltk.*
import harness.Find

/** Drawing with the mouse. The pad starts blank (drawn into an image, it
  * has no ink) and Clear keeps it so. The strokes come from the pad's
  * `handle` hook reading the mouse position (`App.eventX`/`eventY`), which
  * only real mouse events set, so drawing isn't checked.
  */
object SketchPad extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/SketchPad.scala",
    "I want to draw with the mouse",
    harness.Ref("Qt widgets examples: Scribble", "https://doc.qt.io/qt-6/examples-widgets.html"),
  )
  def run(): Unit = _root_.recipes.SketchPad.main(Array.empty)

  override def selfTest(): Unit =
    val pad   = Find.all[CustomWidget].head
    val clear = Find.labelled[Button]("Clear")
    def blank = { val ink = inked(pad); !(0 until pad.w by 10).exists(x => (0 until pad.h by 10).exists(ink(x, _))) }

    assert(blank, "ink on a new pad")
    // Not checked: drags drawing strokes and a click drawing a dot (nor the face
    // for the screenshot), as cfltk can't set event data (the mouse position).
    Find.press(clear)
    assert(blank, "ink after Clear")

  /** Whether the pad, drawn into an image, has ink at or next to (x, y). */
  private def inked(pad: Widget): (Int, Int) => Boolean =
    Using.resource(ImageSurface(pad.w, pad.h)) { surf =>
      surf.draw(pad)
      Using.resource(surf.image()) { img =>
        val (iw, ih, d) = (img.dataW, img.dataH, img.depth)
        val px          = img.toRgbData
        def dark(x: Int, y: Int) = x >= 0 && y >= 0 && x < iw && y < ih && (px((y * iw + x) * d) & 0xff) < 100
        (x, y) => (-1 to 1).exists(dx => (-1 to 1).exists(dy => dark(x + dx, y + dy)))
      }
    }
