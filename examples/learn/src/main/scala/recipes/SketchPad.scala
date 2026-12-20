// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** Drawing with the mouse: each drag adds a stroke, kept as a list of
  * points and drawn again by the draw hook whenever FLTK asks. A button
  * clears the pad.
  */
object SketchPad:
  def main(args: Array[String]): Unit =
    val window = Window(400, 340, "Sketch")
    val pad    = CustomWidget(10, 10, 380, 280)
    val clear  = Button(300, 300, 90, 30, "Clear")
    window.end()

    // The strokes, oldest first; points relative to the pad's top-left corner.
    var strokes = Vector.empty[Vector[(Int, Int)]]
    def here(p: Widget) = (App.eventX - p.x, App.eventY - p.y)

    pad.draw({ p =>
      Draw.clipped(p.x, p.y, p.w, p.h) {
        Draw.setDrawColor(Color.White)
        Draw.rectf(p.x, p.y, p.w, p.h)
        Draw.setDrawColor(Color.Black)
        Draw.setLineStyle(LineStyle.Solid | LineStyle.CapRound | LineStyle.JoinRound, 3)
        for stroke <- strokes do
          if stroke.size == 1 then Draw.rectf(p.x + stroke(0)._1 - 1, p.y + stroke(0)._2 - 1, 3, 3) // a click: a dot
          for ((x1, y1), (x2, y2)) <- stroke.zip(stroke.tail) do Draw.line(p.x + x1, p.y + y1, p.x + x2, p.y + y2)
        Draw.setLineStyle(LineStyle.Solid) // the line style is global: put the default back
      }
    }, superDraw = false)

    pad.handle { (p, ev) =>
      ev match
        case Event.Push => // true: "I want this click", so FLTK sends the drags here too
          strokes = strokes :+ Vector(here(p)); p.redraw(); true
        case Event.Drag =>
          strokes = strokes.init :+ (strokes.last :+ here(p)); p.redraw(); true
        case _ => false
    }
    clear.setCallback { _ => strokes = Vector.empty; pad.redraw() }

    window.show()
    App.run()
