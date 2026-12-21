# A drawing program

This chapter builds a small paint program in eight steps. It starts with a canvas that takes
clicks, then adds strokes, shapes and a tool bar, colours and line widths, undo, a status bar, an
offscreen buffer, and export to SVG. It builds on [Drawing and custom widgets](tutorial-drawing.md);
the [circle drawer](tutorial-7guis.md#6-circle-drawer) is a smaller relative.

Each step is a directory in `examples/learn/src/main/scala/paint/` (`step1` to `step8`) that
compiles with fltk-core alone. Run one with

```sh
examples/learn/run.sh paint.step8.Paint
```

The code below is copied from those files by `tools/gen-book.py`, which refuses to build the manual
if they differ. From step 4 on, only the new parts are shown. `examples/upstream/smoke.sh learn/paint`
checks every step. From step 3 on, the window is a class whose methods (`press`, `drag`, `release`)
are what the mouse does, so a check can call them, draw the canvas into an image, and read the pixels.

## Step 1: a canvas

<!-- snippet: ../../examples/learn/src/main/scala/paint/step1/Paint.scala -->
```scala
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
```

![Step 1](../screenshots/learn_paint_step1.png)

- **A `CustomWidget` is a blank widget**: it draws nothing and ignores events until you give it a
  `draw` and a `handle` hook. `superDraw = false` says there is nothing of its own to draw first.
- **Events change data; drawing reads it.** The handler adds a dot and calls `redraw()`, which only
  marks the canvas as needing paint. FLTK calls the draw hook soon after, and also whenever the
  window is uncovered or resized, so the draw hook must be able to paint everything from the data.
- `App.eventX` and `App.eventY` are window coordinates. Subtracting the canvas's position makes
  the dots relative to the canvas.

## Step 2: strokes

<!-- snippet: ../../examples/learn/src/main/scala/paint/step2/Paint.scala -->
```scala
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
```

![Step 2](../screenshots/learn_paint_step2.png)

- **`Push` returning `true` claims the mouse.** FLTK then sends this widget the `Drag` events and
  the final `Released`, even when the mouse leaves it.
- **The line style is global** to FLTK's drawing, like the colour. Set it, draw, and put
  `LineStyle.Solid` back, or the next widget FLTK draws inherits 3-pixel lines.
- A stroke of one point (a click without a drag) is drawn as a zero-length line, which round caps
  turn into a dot.
- The [sketch pad recipe](recipes.md) is this step with a Clear button.

## Step 3: shapes and a tool bar

A shape is data: the tool that made it and the points of the drag.

<!-- snippet: ../../examples/learn/src/main/scala/paint/step3/Shape.scala -->
```scala
package paint.step3

import fltk.*

enum Tool:
  case Pen, Line, Rectangle, Ellipse

/** A shape: the tool that made it and the points of the drag, relative to
  * the canvas. A pen keeps every point; the others only need the first and
  * the last, the corners of the box they fit in.
  */
final case class Shape(tool: Tool, points: Vector[(Int, Int)]):
  /** The same shape, with the mouse now at (x, y). */
  def to(x: Int, y: Int): Shape =
    if tool == Tool.Pen then copy(points = points :+ (x, y)) else copy(points = Vector(points.head, (x, y)))

  /** Draws it on a canvas whose corner is at (ox, oy). */
  def draw(ox: Int, oy: Int): Unit =
    val ((x1, y1), (x2, y2)) = (points.head, points.last)
    val (left, top, w, h) = (ox + (x1 min x2), oy + (y1 min y2), (x2 - x1).abs + 1, (y2 - y1).abs + 1)
    tool match
      case Tool.Pen =>
        if points.size == 1 then Draw.line(ox + x1, oy + y1, ox + x1, oy + y1) // a click: a dot
        for ((a, b), (c, d)) <- points.zip(points.tail) do Draw.line(ox + a, oy + b, ox + c, oy + d)
      case Tool.Line      => Draw.line(ox + x1, oy + y1, ox + x2, oy + y2)
      case Tool.Rectangle => Draw.rect(left, top, w, h)
      case Tool.Ellipse   => Draw.arc(left, top, w, h, 0, 360)
```

<!-- snippet: ../../examples/learn/src/main/scala/paint/step3/Paint.scala -->
```scala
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
```

![Step 3](../screenshots/learn_paint_step3.png)

- **`drawing` is the shape following the mouse.** It's drawn over the finished shapes and joins
  them on `release`. Until then nothing is final, so a rectangle can grow and shrink as you drag.
- **Each shape draws itself** given the canvas's corner. The canvas doesn't know what a rectangle
  is, so adding a tool means adding a case to `Tool` and to `draw`.
- **`RadioButton`s in one group exclude each other**: pressing one releases the others. The tool
  bar is a `Flex` row, so they share one parent. `value = true` presses the first one from code.
- `Draw.clipped` keeps a shape dragged past the canvas's edge from drawing over the tool bar.

## Step 4: colour, width and an eraser

Each shape now carries its colour and width, and sets them before drawing:

<!-- snippet: ../../examples/learn/src/main/scala/paint/step4/Shape.scala -->
```scala
package paint.step4

import fltk.*

enum Tool:
  case Pen, Line, Rectangle, Ellipse, Eraser

/** A shape: the tool that made it, the points of the drag (relative to the
  * canvas), its colour and its line width. A pen or an eraser keeps every
  * point; the others only need the first and the last.
  */
final case class Shape(tool: Tool, points: Vector[(Int, Int)], color: Color = Color.Black, width: Int = 3):
  /** The same shape, with the mouse now at (x, y). */
  def to(x: Int, y: Int): Shape =
    if tool == Tool.Pen || tool == Tool.Eraser then copy(points = points :+ (x, y)) else copy(points = Vector(points.head, (x, y)))

  /** Draws it on a canvas whose corner is at (ox, oy). */
  def draw(ox: Int, oy: Int): Unit =
    val ((x1, y1), (x2, y2)) = (points.head, points.last)
    val (left, top, w, h) = (ox + (x1 min x2), oy + (y1 min y2), (x2 - x1).abs + 1, (y2 - y1).abs + 1)
    // Each shape sets its own colour and width: the line style is global.
    Draw.setDrawColor(if tool == Tool.Eraser then Color.White else color)
    Draw.setLineStyle(LineStyle.Solid | LineStyle.CapRound | LineStyle.JoinRound, width)
    tool match
      case Tool.Pen | Tool.Eraser =>
        if points.size == 1 then Draw.line(ox + x1, oy + y1, ox + x1, oy + y1) // a click: a dot
        for ((a, b), (c, d)) <- points.zip(points.tail) do Draw.line(ox + a, oy + b, ox + c, oy + d)
      case Tool.Line      => Draw.line(ox + x1, oy + y1, ox + x2, oy + y2)
      case Tool.Rectangle => Draw.rect(left, top, w, h)
      case Tool.Ellipse   => Draw.arc(left, top, w, h, 0, 360)
```

The tool bar gets a colour button and a width spinner:

<!-- snippet: ../../examples/learn/src/main/scala/paint/step4/Paint.scala#style -->
```scala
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
```

![Step 4](../screenshots/learn_paint_step4.png)

- **`Dialog.colorChooser` waits for the user** and returns the colour picked, or `None` if the
  chooser was cancelled. `Color.toRgb` gives the starting colour, `Color.rgb` makes one from the
  answer.
- **A button's `color` is its background**, and `selectionColor` is the background while it's
  pressed. Setting both makes the button a colour swatch.
- **The eraser is a pen that draws white.** It doesn't remove shapes, it covers them, which is
  also how undo will treat it: as one more shape.
- The `Spinner`'s callback runs when its value changes, by typing or with its arrows.

## Step 5: undo and redo

The history is a small generic class:

<!-- snippet: ../../examples/learn/src/main/scala/paint/step5/History.scala -->
```scala
package paint.step5

/** A value with its past and its future, for Undo and Redo. Immutable
  * values make this cheap: keeping the old one is keeping a reference.
  */
final case class History[A](now: A, past: List[A] = Nil, future: List[A] = Nil):
  /** A new present. The future is forgotten: there is nothing left to redo. */
  def set(next: A): History[A] = if next == now then this else History(next, now :: past, Nil)
  def canUndo: Boolean = past.nonEmpty
  def canRedo: Boolean = future.nonEmpty
  def undo: History[A] = past match
    case before :: older => History(before, older, now :: future)
    case Nil             => this
  def redo: History[A] = future match
    case after :: later => History(after, now :: past, later)
    case Nil            => this
```

The picture is now the history's present:

<!-- snippet: ../../examples/learn/src/main/scala/paint/step5/Paint.scala#history -->
```scala
var history = History(Vector.empty[Shape])
def shapes: Vector[Shape] = history.now
```

<!-- snippet: ../../examples/learn/src/main/scala/paint/step5/Paint.scala#change -->
```scala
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
```

![Step 5](../screenshots/learn_paint_step5.png)

- **Immutable values make undo cheap.** `Vector[Shape]` is never changed in place, so keeping the
  previous picture is keeping a reference to it. Nothing is copied.
- **Every change goes through `change`**, which also updates what depends on the history: the menu
  items' active state and the canvas.
- **Clear is a change like any other**, so it can be undone.
- `Shortcut.Command | Shortcut.Shift | 'z'` is Shift-Cmd-Z on macOS and Shift-Ctrl-Z elsewhere.
- `menu.findItem(path)` finds an item by the path it was added with.

## Step 6: a status bar and a cursor

The window becomes a `Flex` column: the menu, tool bar and status bar keep their heights, and the
canvas takes the rest when the window is resized.

<!-- snippet: ../../examples/learn/src/main/scala/paint/step6/Paint.scala#layout -->
```scala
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
```

<!-- snippet: ../../examples/learn/src/main/scala/paint/step6/Paint.scala#events -->
```scala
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
  status.label = f"  $at%-12s ${shapes.size} shapes    $tool"
```

![Step 6](../screenshots/learn_paint_step6.png)

- **`Move` events only come after `Enter` was accepted**, as in the circle drawer.
- **The cursor belongs to the window**, not the widget: `window.setCursor` on `Enter`, and back to
  `Cursor.Default` on `Leave`. FLTK has no getter for it.
- `column.setPad(0)` removes the gaps a `Flex` puts between children by default, so the bars touch.

## Step 7: an offscreen buffer

Up to step 6, every mouse move during a drag redraws every shape. With hundreds of strokes that
adds up. An `Offscreen` is an image FLTK can draw into and copy from quickly, so the finished
shapes are drawn into it once, and each redraw during a drag copies it, then draws only the shape
being dragged:

<!-- snippet: ../../examples/learn/src/main/scala/paint/step7/Paint.scala#buffer -->
```scala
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
```

![Step 7](../screenshots/learn_paint_step7.png)

- **The buffer is redrawn only when the picture changes**: `change` sets `bufferIsCurrent` to
  false, and the next draw paints the shapes into the buffer again. The status bar shows how many
  times that happened. The check drags a shape over twenty strokes and verifies the buffer isn't
  redrawn during the drag.
- **`drawing { }` sends drawing into the buffer** for the duration of the block. Inside it, the
  canvas's corner is (0, 0), so `paintShapes` draws at 0, 0.
- **An `Offscreen` holds memory outside the Scala heap** and must be closed. The draw hook closes
  the old one when the canvas changes size and makes a new one.

## Step 8: export as SVG

<!-- snippet: ../../examples/learn/src/main/scala/paint/step8/Paint.scala#export -->
```scala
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
```

![Step 8](../screenshots/learn_paint_step8.png)

- **The same drawing code works on any surface.** `paintShapes` drew into the offscreen buffer in
  step 7. Here it draws into an `SvgFileSurface`, and FLTK turns each line, rectangle and arc into
  SVG elements, so the file stays sharp at any size.
- **Closing the surface finishes the file**: `Using.resource` closes it even if drawing throws.
- `ImageSurface` works the same way and gives an image. The checks of this chapter use one to read
  pixels.

### Things to try

- Put the canvas in a `Scroll`, with a fixed picture size larger than the window.
- Select and move shapes: a hit test like the circle drawer's, and a `Move` tool.
- Print the picture: `Printer` prints the canvas widget (`printWidget`) on a page (`beginJob`,
  `beginPage`, `endPage`, `endJob`). The print dialog is the system's.
