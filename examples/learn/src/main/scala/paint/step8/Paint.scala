// Paint, step 8 of the scala-native-fltk tutorial (docs/manual/tutorial-paint.md). CC0-1.0: copy freely.

package paint.step8

import scala.util.Using

import fltk.*

/** Step 8: File/Export as SVG writes the picture as a vector file. */
final class Paint:
  var history = History(Vector.empty[Shape])
  def shapes: Vector[Shape] = history.now
  /** The shape being dragged out, drawn over the others until it's done. */
  var drawing: Option[Shape] = None
  var tool  = Tool.Pen
  var color = Color.Black
  var width = 3

  // A column: the bars keep their height, the canvas takes the rest.
  val window = Window(640, 530, "Paint")
  val column = Flex(0, 0, 640, 530).column()
  column.setPad(0)
  val menu = MenuBar()
  column.fixed(menu, 25)
  // Radio buttons in the same group: pressing one releases the others.
  val toolbar = Flex.row()
  column.fixed(toolbar, 36)
  toolbar.setMargin(4)
  val toolButtons = for t <- Tool.values.toList yield
    val b = RadioButton()
    b.label = t.toString
    b.setCallback { _ => tool = t; showStatus(None) }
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
  val canvas = CustomWidget()
  val status = Frame()
  status.box = BoxType.ThinDownBox
  status.align = Align.Left | Align.Inside
  column.fixed(status, 24)
  column.end()
  window.end()
  window.resizable(column)

  /** The finished shapes, drawn, and the size they were drawn for. */
  private var buffer: Option[(Offscreen, Int, Int)] = None
  /** Whether the buffer shows `shapes` as they are now. */
  private var bufferIsCurrent = false
  /** How many times the finished shapes were drawn into the buffer. */
  var bufferDraws = 0

  /** White, then the finished shapes, with the canvas's corner at (0, 0). */
  def paintShapes(): Unit =
    Draw.setDrawColor(Color.White)
    Draw.rectf(0, 0, canvas.w, canvas.h)
    for s <- shapes do s.draw(0, 0)
    Draw.setLineStyle(LineStyle.Solid)

  canvas.draw({ c =>
    // A buffer of the canvas's size: a new one after a resize.
    val b = buffer match
      case Some((b, w, h)) if w == c.w && h == c.h => b
      case old =>
        old.foreach(_._1.close())
        val b = Offscreen(c.w, c.h)
        buffer = Some((b, c.w, c.h))
        bufferIsCurrent = false
        b
    if !bufferIsCurrent then
      b.drawing(paintShapes())
      bufferIsCurrent = true
      bufferDraws += 1
    Draw.clipped(c.x, c.y, c.w, c.h) {
      b.copy(c.x, c.y, c.w, c.h)
      for s <- drawing do s.draw(c.x, c.y)
      Draw.setLineStyle(LineStyle.Solid)
    }
  }, superDraw = false)

  // The handler turns events into calls; the calls are the program.
  canvas.handle { (c, event) =>
    val (x, y) = (App.eventX - c.x, App.eventY - c.y)
    event match
      case Event.Push     => press(x, y); true
      case Event.Drag     => drag(x, y); showStatus(Some((x, y))); true
      case Event.Released => release(); true
      // Accepting Enter brings the Move events; the cursor is the window's.
      case Event.Enter    => window.setCursor(Cursor.Cross); showStatus(Some((x, y))); true
      case Event.Move     => showStatus(Some((x, y))); true
      case Event.Leave    => window.setCursor(Cursor.Default); showStatus(None); true
      case _              => false
  }

  /** The mouse position (if over the canvas), the shape count and the tool. */
  def showStatus(mouse: Option[(Int, Int)]): Unit =
    val at = mouse.fold("")((x, y) => s"$x, $y")
    status.label = f"  $at%-12s ${shapes.size} shapes    $tool    buffer drawn: $bufferDraws"

  def press(x: Int, y: Int): Unit =
    drawing = Some(Shape(tool, Vector((x, y)), color, width))
    canvas.redraw()

  def drag(x: Int, y: Int): Unit =
    drawing = drawing.map(_.to(x, y))
    canvas.redraw()

  def release(): Unit =
    val finished = drawing
    drawing = None
    change(history.set(shapes ++ finished))

  /** Every change of the picture goes through here. */
  def change(next: History[Vector[Shape]]): Unit =
    history = next
    bufferIsCurrent = false // drawn again at the next draw
    showStatus(None)
    for item <- menu.findItem("&Edit/&Undo") do if history.canUndo then item.activate() else item.deactivate()
    for item <- menu.findItem("&Edit/&Redo") do if history.canRedo then item.activate() else item.deactivate()
    canvas.redraw()

  menu.add("&File/&Clear", Shortcut.Command | 'n')(_ => change(history.set(Vector.empty)))
  menu.add("&Edit/&Undo", Shortcut.Command | 'z')(_ => change(history.undo))
  menu.add("&Edit/&Redo", Shortcut.Command | Shortcut.Shift | 'z')(_ => change(history.redo))
  // ANCHOR: export
  /** Writes the picture to `file` as SVG: the same drawing code as for the
    * screen, sent to another surface. Each shape becomes SVG elements.
    */
  def exportSvg(file: java.io.File): Unit =
    Using.resource(SvgFileSurface(canvas.w, canvas.h, file.getPath))(_.drawing(paintShapes()))

  menu.add("&File/&Export as SVG", Shortcut.Command | 'e') { _ =>
    // The temp directory keeps the tutorial tidy; a real program would ask
    // where, with a NativeFileChooser.
    val file = java.io.File(System.getProperty("java.io.tmpdir"), "paint.svg")
    try
      exportSvg(file)
      status.label = s"  Exported ${file.getName}, in the temp directory"
    catch case e: java.io.IOException => Dialog.alert(s"Couldn't export: ${e.getMessage}")
  }
  // ANCHOR_END: export
  change(history)

object Paint:
  def main(args: Array[String]): Unit =
    Paint().window.show()
    App.run()
