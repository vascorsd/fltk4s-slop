// Paint, step 3 of the scala-native-fltk tutorial (docs/manual/tutorial-paint.md). CC0-1.0: copy freely.

package paint.step3

import fltk.*

/** Step 3: shapes. A tool bar picks a pen, a line, a rectangle or an
  * ellipse; the shape follows the mouse until it's released.
  */
final class Paint:
  var shapes = Vector.empty[Shape]
  /** The shape being dragged out, drawn over the others until it's done. */
  var drawing: Option[Shape] = None
  var tool = Tool.Pen

  val window = Window(640, 480, "Paint")
  // Radio buttons in the same group: pressing one releases the others.
  val toolbar = Flex(0, 0, 640, 36).row()
  toolbar.setMargin(4)
  val toolButtons = for t <- Tool.values.toList yield
    val b = RadioButton()
    b.label = t.toString
    b.setCallback(_ => tool = t)
    toolbar.fixed(b, 90)
    b
  Frame() // the rest of the row
  toolbar.end()
  toolButtons.head.value = true
  val canvas = CustomWidget(0, 36, 640, 444)
  window.end()
  window.resizable(canvas)

  canvas.draw({ c =>
    Draw.clipped(c.x, c.y, c.w, c.h) {
      Draw.setDrawColor(Color.White)
      Draw.rectf(c.x, c.y, c.w, c.h)
      Draw.setDrawColor(Color.Black)
      Draw.setLineStyle(LineStyle.Solid | LineStyle.CapRound | LineStyle.JoinRound, 3)
      for s <- shapes ++ drawing do s.draw(c.x, c.y)
      Draw.setLineStyle(LineStyle.Solid)
    }
  }, superDraw = false)

  // The handler turns events into calls; the calls are the program.
  canvas.handle { (c, event) =>
    val (x, y) = (App.eventX - c.x, App.eventY - c.y)
    event match
      case Event.Push     => press(x, y); true
      case Event.Drag     => drag(x, y); true
      case Event.Released => release(); true
      case _              => false
  }

  def press(x: Int, y: Int): Unit =
    drawing = Some(Shape(tool, Vector((x, y))))
    canvas.redraw()

  def drag(x: Int, y: Int): Unit =
    drawing = drawing.map(_.to(x, y))
    canvas.redraw()

  def release(): Unit =
    shapes = shapes ++ drawing
    drawing = None
    canvas.redraw()

object Paint:
  def main(args: Array[String]): Unit =
    Paint().window.show()
    App.run()
