package learn.recipes

import scala.util.Using

import fltk.*
import harness.Find

/** Drawing with the mouse. The check drags real mouse events (push, drags,
  * release, through FLTK's dispatch) across the pad and looks for ink in
  * the pad drawn into an image; Clear wipes it. It ends with a drawn face.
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
    def at(points: (Int, Int)*) = points.map((x, y) => (pad.x + x, pad.y + y)) // pad to window coordinates

    Find.drag(pad, at((20, 40), (100, 40), (180, 40)))
    Find.drag(pad, at((50, 150))) // a click: a dot
    val ink = inked(pad)
    assert(Seq(20, 60, 100, 140, 179).forall(ink(_, 40)), "no line along the drag")
    assert(ink(50, 150), "no dot where the pad was clicked")
    assert(!ink(100, 100) && !ink(250, 40) && !ink(100, 60), "ink where nothing was drawn")

    Find.click(clear, clear.x + 10, clear.y + 10)
    assert(!inked(pad)(100, 40), "Clear left the line")

    // A face for the screenshot: one stroke per circle or arc.
    def arc(cx: Int, cy: Int, r: Int, startDeg: Int, endDeg: Int) =
      at((startDeg to endDeg by 10).map { a =>
        val t = math.toRadians(a)
        (cx + math.round(r * math.cos(t)).toInt, cy + math.round(r * math.sin(t)).toInt)
      }*)
    Find.drag(pad, arc(190, 140, 110, 0, 360))
    Find.drag(pad, arc(150, 105, 10, 0, 360))
    Find.drag(pad, arc(230, 105, 10, 0, 360))
    Find.drag(pad, arc(190, 140, 65, 30, 150)) // the smile: y grows downwards
    val face = inked(pad)
    assert(face(300, 140) && face(190, 30) && face(190, 205), "the face wasn't drawn")
    assert(!face(190, 140), "ink in the middle of the face")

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
