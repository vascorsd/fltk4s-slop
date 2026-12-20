// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** A widget that draws itself: a bar chart of a week of numbers, drawn in a
  * draw hook from Scala data. A button switches the data and redraws.
  */
object BarChart:
  val weeks = Vector(
    Vector("Mon" -> 120, "Tue" -> 95, "Wed" -> 140, "Thu" -> 80, "Fri" -> 160, "Sat" -> 60, "Sun" -> 40),
    Vector("Mon" -> 100, "Tue" -> 130, "Wed" -> 90, "Thu" -> 150, "Fri" -> 170, "Sat" -> 70, "Sun" -> 50),
  )

  def main(args: Array[String]): Unit =
    val window = Window(420, 300, "Visitors")
    val chart  = CustomWidget(10, 10, 400, 240)
    val title  = Frame(10, 260, 280, 30, "Visitors per day, week 1")
    title.align = Align.Left | Align.Inside
    val next = Button(300, 260, 110, 30, "Next week")
    window.end()

    var week = 0
    chart.draw({ c =>
      val data = weeks(week)
      Draw.clipped(c.x, c.y, c.w, c.h) { // never draw outside the widget
        Draw.setDrawColor(Color.White)
        Draw.rectf(c.x, c.y, c.w, c.h)
        // Widget coordinates are the window's: everything is relative to c.x and c.y.
        val top    = c.y + 25          // room for the numbers above the bars
        val bottom = c.y + c.h - 25    // and for the day names below
        val slot   = c.w / data.size
        val max    = data.map(_._2).max
        Draw.setFont(Font.Helvetica, 12)
        for ((day, value), i) <- data.zipWithIndex do
          val x      = c.x + i * slot
          val height = (bottom - top) * value / max
          Draw.setDrawColor(Color.fromHex(0x4070c0))
          Draw.rectf(x + slot / 4, bottom - height, slot / 2, height)
          Draw.setDrawColor(Color.Black)
          Draw.drawTextBox(value.toString, x, bottom - height - 20, slot, 20, Align.Center)
          Draw.drawTextBox(day, x, bottom, slot, 25, Align.Center)
        Draw.line(c.x + 5, bottom, c.x + c.w - 5, bottom)
      }
    }, superDraw = false) // a blank widget: nothing of FLTK's to draw first

    next.setCallback { _ =>
      week = (week + 1) % weeks.size
      title.label = s"Visitors per day, week ${week + 1}"
      chart.redraw() // the data changed: ask FLTK to call the draw hook again
    }

    window.show()
    App.run()
