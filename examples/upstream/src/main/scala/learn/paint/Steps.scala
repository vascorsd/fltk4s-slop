package learn.paint

import scala.util.Using

import fltk.*
import harness.Find
import _root_.paint.{step1, step2, step3, step4, step5, step6, step7, step8}

/** Helpers shared by the paint steps' checks. A check can't move the mouse
  * (cfltk can't set event data): from step 3 on it calls what the canvas's
  * handler calls (`press`, `drag`, `release`), then draws the canvas into
  * an image and reads its pixels.
  */
private object Canvas:
  val White = (255, 255, 255)

  /** The colours at `points` of `canvas`, as drawn now. */
  def pixels(canvas: Widget, points: (Int, Int)*): List[(Int, Int, Int)] =
    Using.resource(ImageSurface(canvas.w, canvas.h)) { surf =>
      surf.draw(canvas)
      Using.resource(surf.image()) { img =>
        val d = img.toRgbData
        points.toList.map { (x, y) =>
          val i = (y * canvas.w + x) * img.depth
          (d(i) & 0xff, d(i + 1) & 0xff, d(i + 2) & 0xff)
        }
      }
    }
  def pixel(canvas: Widget, x: Int, y: Int) = pixels(canvas, (x, y)).head

  /** A rectangle from (20, 20) to (120, 80): its left edge is at x = 20. */
  def dark(c: (Int, Int, Int)) = c._1 + c._2 + c._3 < 200

/** Paint, step 1: a canvas that takes clicks. */
object Step1 extends harness.Example:
  def source = harness.Source.tutorial("paint/step1", "Paint, step 1: a canvas that draws a dot where it's clicked")
  def run(): Unit = step1.Paint.main(Array.empty)

  override def selfTest(): Unit =
    val canvas = Find.all[CustomWidget].head
    assert(canvas.w == 640 && canvas.h == 480, s"canvas ${canvas.w}x${canvas.h}")
    assert(Canvas.pixel(canvas, 600, 450) == Canvas.White, "the canvas isn't white")
    assert(!canvas.handleEvent(Event.Move), "the canvas took a Move")
    assert(canvas.handleEvent(Event.Push), "the canvas refused a click")

/** Paint, step 2: strokes. */
object Step2 extends harness.Example:
  def source = harness.Source.tutorial("paint/step2", "Paint, step 2: drawing with the mouse")
  def run(): Unit = step2.Paint.main(Array.empty)

  override def selfTest(): Unit =
    val canvas = Find.all[CustomWidget].head
    assert(Canvas.pixel(canvas, 600, 450) == Canvas.White, "the canvas isn't white")
    for e <- List(Event.Push, Event.Drag, Event.Released) do assert(canvas.handleEvent(e), s"the canvas refused $e")
    assert(!canvas.handleEvent(Event.Move), "the canvas took a Move")

/** Paint, step 3: shapes and a tool bar. */
object Step3 extends harness.Example:
  def source = harness.Source.tutorial("paint/step3", "Paint, step 3: shapes as data, and a tool bar")
  private var app: step3.Paint = null
  def run(): Unit = { app = step3.Paint(); app.window.show(); App.run() }

  override def selfTest(): Unit =
    import step3.{Shape, Tool}
    assert(Shape(Tool.Line, Vector((1, 1))).to(5, 5).to(9, 2).points == Vector((1, 1), (9, 2)), "a line keeps two points")
    assert(Shape(Tool.Pen, Vector((1, 1))).to(5, 5).to(9, 2).points.size == 3, "a pen keeps every point")
    Find.press(app.toolButtons(2))
    assert(app.tool == Tool.Rectangle && !app.toolButtons(0).value, s"tool ${app.tool}")
    app.press(20, 20); app.drag(60, 50); app.drag(120, 80)
    assert(app.drawing.isDefined && app.shapes.isEmpty, "the shape isn't being drawn")
    assert(Canvas.dark(Canvas.pixel(app.canvas, 20, 50)), "no preview while dragging")
    app.release()
    assert(app.shapes == Vector(Shape(Tool.Rectangle, Vector((20, 20), (120, 80)))), s"shapes ${app.shapes}")
    val List(edge, inside) = Canvas.pixels(app.canvas, (20, 50), (70, 50))
    assert(Canvas.dark(edge) && inside == Canvas.White, s"rectangle: edge $edge, inside $inside")
    Find.press(app.toolButtons(3))
    app.press(200, 20); app.drag(300, 120); app.release()
    val List(left, middle) = Canvas.pixels(app.canvas, (200, 70), (250, 70))
    assert(Canvas.dark(left) && middle == Canvas.White, s"ellipse: left $left, middle $middle")
    // A click without a drag: a zero-length line, which the round cap makes a dot.
    Find.press(app.toolButtons(0))
    app.press(400, 300); app.release()
    val List(dot, beside) = Canvas.pixels(app.canvas, (400, 300), (401, 300))
    assert(Canvas.dark(dot) && Canvas.dark(beside), s"a click drew no dot: $dot, $beside")

/** Paint, step 4: colour, width, eraser. */
object Step4 extends harness.Example:
  def source = harness.Source.tutorial("paint/step4", "Paint, step 4: colour, line width and an eraser")
  private var app: step4.Paint = null
  def run(): Unit = { app = step4.Paint(); app.window.show(); App.run() }

  override def selfTest(): Unit =
    import step4.Tool
    app.setColor(Color.rgb(255, 0, 0))
    app.widthSpinner.value = 9; app.widthSpinner.doCallback()
    assert(app.width == 9 && app.colorButton.color == Color.rgb(255, 0, 0), "style")
    Find.press(app.toolButtons(1)) // line
    app.press(20, 50); app.drag(300, 50); app.release()
    val List(on, edge, off) = Canvas.pixels(app.canvas, (150, 50), (150, 53), (150, 58))
    assert(on == (255, 0, 0) && edge == (255, 0, 0) && off == Canvas.White, s"a 9-pixel red line: $on, $edge, $off")
    Find.press(app.toolButtons(4)) // eraser
    app.press(150, 20); app.drag(150, 80); app.release()
    assert(Canvas.pixel(app.canvas, 150, 50) == Canvas.White, "the eraser left the line")
    assert(Canvas.pixel(app.canvas, 100, 50) == (255, 0, 0), "the eraser took too much")

/** Paint, step 5: undo and redo. */
object Step5 extends harness.Example:
  def source = harness.Source.tutorial("paint/step5", "Paint, step 5: undo and redo from a menu")
  private var app: step5.Paint = null
  def run(): Unit = { app = step5.Paint(); app.window.show(); App.run() }

  override def selfTest(): Unit =
    import step5.History
    val h = History(0).set(1).set(2)
    assert(h.undo.now == 1 && h.undo.undo.now == 0 && h.undo.redo == h && h.undo.set(5).canRedo == false, "History")
    assert(History(0).set(0) == History(0), "setting the same value made history")
    def item(path: String) = app.menu.findItem(path).get
    assert(!item("&Edit/&Undo").active && !item("&Edit/&Redo").active, "Undo or Redo active at the start")
    app.press(20, 20); app.drag(100, 100); app.release()
    app.press(200, 20); app.drag(200, 100); app.release()
    assert(app.shapes.size == 2 && item("&Edit/&Undo").active, "two shapes")
    Find.pickMenuItem(app.menu, "&Edit/&Undo")
    assert(app.shapes.size == 1 && item("&Edit/&Redo").active, "undo")
    assert(Canvas.pixel(app.canvas, 200, 60) == Canvas.White, "the undone stroke is still drawn")
    Find.pickMenuItem(app.menu, "&Edit/&Redo")
    assert(app.shapes.size == 2 && !item("&Edit/&Redo").active, "redo")
    Find.pickMenuItem(app.menu, "&File/&Clear")
    assert(app.shapes.isEmpty && item("&Edit/&Undo").active, "clear")
    Find.pickMenuItem(app.menu, "&Edit/&Undo")
    assert(app.shapes.size == 2, "Clear couldn't be undone")

/** Paint, step 6: status bar, cursor, a layout that resizes. */
object Step6 extends harness.Example:
  def source = harness.Source.tutorial("paint/step6", "Paint, step 6: a status bar and a cross-hair cursor")
  private var app: step6.Paint = null
  def run(): Unit = { app = step6.Paint(); app.window.show(); App.run() }

  override def selfTest(): Unit =
    assert(app.canvas.h == 530 - 25 - 36 - 24 && app.canvas.w == 640, s"canvas ${app.canvas.w}x${app.canvas.h}")
    app.showStatus(Some((12, 34)))
    assert(app.status.label.contains("12, 34") && app.status.label.contains("0 shapes") && app.status.label.contains("Pen"),
      s"status '${app.status.label}'")
    app.press(20, 20); app.drag(100, 100); app.release()
    assert(app.status.label.contains("1 shapes"), s"status '${app.status.label}'")
    app.window.resize(app.window.x, app.window.y, 800, 600)
    assert(app.canvas.w == 800 && app.canvas.h == 600 - 85 && app.status.h == 24, s"resized: canvas ${app.canvas.w}x${app.canvas.h}")
    app.window.resize(app.window.x, app.window.y, 640, 530)

/** Paint, step 7: an offscreen buffer. */
object Step7 extends harness.Example:
  def source = harness.Source.tutorial("paint/step7", "Paint, step 7: faster drawing with an offscreen buffer")
  private var app: step7.Paint = null
  def run(): Unit = { app = step7.Paint(); app.window.show(); App.run() }

  override def selfTest(): Unit =
    for i <- 0 until 20 do { app.press(20 + i * 10, 20); app.drag(20 + i * 10, 200); app.release() }
    Canvas.pixel(app.canvas, 0, 0)
    val n = app.bufferDraws
    // Dragging out a new shape copies the buffer; the finished ones aren't drawn again.
    app.press(400, 300)
    for x <- 401 to 420 do { app.drag(x, 300); Canvas.pixel(app.canvas, 0, 0) }
    assert(app.bufferDraws == n, s"the buffer was drawn ${app.bufferDraws - n} times during a drag")
    assert(Canvas.dark(Canvas.pixel(app.canvas, 410, 300)), "no preview over the buffer")
    app.release()
    Canvas.pixel(app.canvas, 0, 0)
    assert(app.bufferDraws == n + 1, s"the buffer wasn't drawn again after a change: ${app.bufferDraws - n}")
    val List(stroke, between) = Canvas.pixels(app.canvas, (20, 100), (25, 100))
    assert(Canvas.dark(stroke) && between == Canvas.White, s"the buffer shows $stroke, $between")
    Find.pickMenuItem(app.menu, "&Edit/&Undo")
    assert(Canvas.pixel(app.canvas, 410, 300) == Canvas.White, "undo didn't redraw the buffer")

/** Paint, step 8: export as SVG. */
object Step8 extends harness.Example:
  def source = harness.Source.tutorial("paint/step8", "Paint, step 8: exporting the picture as SVG")
  private var app: step8.Paint = null
  def run(): Unit = { app = step8.Paint(); app.window.show(); App.run() }

  override def selfTest(): Unit =
    import step8.Tool
    app.setColor(Color.rgb(0, 0, 255))
    Find.press(app.toolButtons(2)) // rectangle
    app.press(20, 20); app.drag(120, 80); app.release()
    Find.press(app.toolButtons(3)) // ellipse
    app.press(200, 20); app.drag(300, 120); app.release()
    val file = java.io.File.createTempFile("paint-check", ".svg")
    try
      app.exportSvg(file)
      val svg = String(java.nio.file.Files.readAllBytes(file.toPath), "UTF-8")
      assert(svg.startsWith("<?xml") && svg.contains("<svg") && svg.trim.endsWith("</svg>"), s"not an SVG file:\n${svg.take(300)}")
      assert(svg.contains("""width="640"""") || svg.contains("width=\"640"), s"size:\n${svg.take(300)}")
      assert(svg.toLowerCase.contains("#0000ff") || svg.contains("rgb(0,0,255)"), s"no blue in:\n$svg")
    finally { val _ = file.delete() }
