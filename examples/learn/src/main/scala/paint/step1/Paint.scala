// Paint, step 1 of the scala-native-fltk tutorial (docs/manual/tutorial-paint.md). CC0-1.0: copy freely.

package paint.step1

import fltk.*

/** Step 1: a canvas. A click puts a dot where it was. */
object Paint:
  def main(args: Array[String]): Unit =
    val window = Window(640, 480, "Paint")
    val canvas = CustomWidget(0, 0, 640, 480)
    window.end()
    window.resizable(canvas)

    // What the canvas shows, as data: the dots, relative to its corner.
    var dots = Vector.empty[(Int, Int)]

    // FLTK calls the draw hook whenever the canvas must be painted: when it
    // appears, when it's uncovered, after redraw(). It paints everything.
    canvas.draw({ c =>
      Draw.setDrawColor(Color.White)
      Draw.rectf(c.x, c.y, c.w, c.h)
      Draw.setDrawColor(Color.Black)
      for (x, y) <- dots do Draw.pie(c.x + x - 4, c.y + y - 4, 9, 9, 0, 360)
    }, superDraw = false) // a CustomWidget draws nothing of its own

    // The handle hook gets the events. It changes the data and asks for a
    // redraw; drawing happens later, in the draw hook.
    canvas.handle { (c, event) =>
      if event == Event.Push then
        dots = dots :+ (App.eventX - c.x, App.eventY - c.y)
        c.redraw()
        true
      else false
    }

    window.show()
    App.run()
