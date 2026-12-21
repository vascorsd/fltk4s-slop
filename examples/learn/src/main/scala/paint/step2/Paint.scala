// Paint, step 2 of the scala-native-fltk tutorial (docs/manual/tutorial-paint.md). CC0-1.0: copy freely.

package paint.step2

import fltk.*

/** Step 2: drawing with the mouse. Each press-drag-release is a stroke. */
object Paint:
  def main(args: Array[String]): Unit =
    val window = Window(640, 480, "Paint")
    val canvas = CustomWidget(0, 0, 640, 480)
    window.end()
    window.resizable(canvas)

    // The strokes, oldest first. A stroke is the points the mouse went through.
    var strokes = Vector.empty[Vector[(Int, Int)]]

    canvas.draw({ c =>
      Draw.setDrawColor(Color.White)
      Draw.rectf(c.x, c.y, c.w, c.h)
      Draw.setDrawColor(Color.Black)
      // Round ends and corners, 3 pixels wide. The line style is global:
      // put the default back afterwards.
      Draw.setLineStyle(LineStyle.Solid | LineStyle.CapRound | LineStyle.JoinRound, 3)
      for stroke <- strokes do
        if stroke.size == 1 then Draw.line(c.x + stroke(0)._1, c.y + stroke(0)._2, c.x + stroke(0)._1, c.y + stroke(0)._2)
        for ((x1, y1), (x2, y2)) <- stroke.zip(stroke.tail) do Draw.line(c.x + x1, c.y + y1, c.x + x2, c.y + y2)
      Draw.setLineStyle(LineStyle.Solid)
    }, superDraw = false)

    canvas.handle { (c, event) =>
      val here = (App.eventX - c.x, App.eventY - c.y)
      event match
        // Returning true for Push is what makes FLTK send this widget the
        // Drag and Released events that follow, wherever the mouse goes.
        case Event.Push => strokes = strokes :+ Vector(here); c.redraw(); true
        case Event.Drag => strokes = strokes.init :+ (strokes.last :+ here); c.redraw(); true
        case Event.Released => true
        case _ => false
    }

    window.show()
    App.run()
