// Paint, step 5 of the scala-native-fltk tutorial (docs/manual/tutorial-paint.md). CC0-1.0: copy freely.

package paint.step5

import fltk.*

/** Step 5: Undo and Redo, in a menu bar with the usual shortcuts. */
final class Paint:
  // ANCHOR: history
  var history = History(Vector.empty[Shape])
  def shapes: Vector[Shape] = history.now
  // ANCHOR_END: history
  /** The shape being dragged out, drawn over the others until it's done. */
  var drawing: Option[Shape] = None
  var tool  = Tool.Pen
  var color = Color.Black
  var width = 3

  val window = Window(640, 505, "Paint")
  val menu   = MenuBar(0, 0, 640, 25)
  // Radio buttons in the same group: pressing one releases the others.
  val toolbar = Flex(0, 25, 640, 36).row()
  toolbar.setMargin(4)
  val toolButtons = for t <- Tool.values.toList yield
    val b = RadioButton()
    b.label = t.toString
    b.setCallback(_ => tool = t)
    toolbar.fixed(b, 80)
    b
  // A button showing the colour: a click opens FLTK's colour chooser.
  val colorButton = Button()
  colorButton.tooltip = "Colour"
  toolbar.fixed(colorButton, 36)
  val widthLabel = Frame()
  widthLabel.label = "Width"
  widthLabel.align = Align.Right | Align.Inside
  toolbar.fixed(widthLabel, 50)
  val widthSpinner = Spinner()
  widthSpinner.setRange(1, 40)
  widthSpinner.step = 1
  widthSpinner.value = width
  toolbar.fixed(widthSpinner, 60)
  Frame() // the rest of the row
  toolbar.end()

  colorButton.setCallback { _ =>
    // Waits for the user; None if the chooser was cancelled.
    for (r, g, b) <- Dialog.colorChooser("Colour", ColorMode.Rgb, color.toRgb) do setColor(Color.rgb(r, g, b))
  }
  widthSpinner.setCallback(s => width = s.value.toInt)

  def setColor(c: Color): Unit =
    color = c
    colorButton.color = c
    colorButton.selectionColor = c // the colour while it's pressed, too
    colorButton.redraw()
  setColor(color)
  toolButtons.head.value = true
  val canvas = CustomWidget(0, 61, 640, 444)
  window.end()
  window.resizable(canvas)

  canvas.draw({ c =>
    Draw.clipped(c.x, c.y, c.w, c.h) {
      Draw.setDrawColor(Color.White)
      Draw.rectf(c.x, c.y, c.w, c.h)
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
    drawing = Some(Shape(tool, Vector((x, y)), color, width))
    canvas.redraw()

  def drag(x: Int, y: Int): Unit =
    drawing = drawing.map(_.to(x, y))
    canvas.redraw()

  // ANCHOR: change
  def release(): Unit =
    val finished = drawing
    drawing = None
    change(history.set(shapes ++ finished))

  /** Every change of the picture goes through here. */
  def change(next: History[Vector[Shape]]): Unit =
    history = next
    for item <- menu.findItem("&Edit/&Undo") do if history.canUndo then item.activate() else item.deactivate()
    for item <- menu.findItem("&Edit/&Redo") do if history.canRedo then item.activate() else item.deactivate()
    canvas.redraw()

  menu.add("&File/&Clear", Shortcut.Command | 'n')(_ => change(history.set(Vector.empty)))
  menu.add("&Edit/&Undo", Shortcut.Command | 'z')(_ => change(history.undo))
  menu.add("&Edit/&Redo", Shortcut.Command | Shortcut.Shift | 'z')(_ => change(history.redo))
  change(history)
  // ANCHOR_END: change

object Paint:
  def main(args: Array[String]): Unit =
    Paint().window.show()
    App.run()
