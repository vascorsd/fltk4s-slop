package fltktest

import fltk.*
import harness.Find

/** Checks [[OffscreenTest]] from outside: the box makes its 1000x1000
  * offscreen the first time it draws; the timer draws lines into it, in
  * colors from the color map's 56-255, and after 300 lines starts afresh on
  * white; the box shows the part of it at the page position (checked with a
  * red square drawn into the offscreen, read back from the window); the drag
  * arithmetic moves the page by how far the mouse went and keeps it in
  * bounds.
  */
object OffscreenTestCheck extends harness.Example:
  def source = harness.Source.fltk("test/offscreen.cxx")
  def run(): Unit = _root_.fltktest.OffscreenTest.main(Array.empty)

  private final case class Rgb(r: Int, g: Int, b: Int)
  /** A capture of w logical pixels across (the image may be scaled up): its pixel at (x, y). */
  private final case class Shot(iw: Int, depth: Int, px: Array[Byte], w: Int):
    def apply(x: Int, y: Int): Rgb =
      val s = iw.toDouble / w
      val i = (((y * s).toInt) * iw + (x * s).toInt) * depth
      Rgb(px(i) & 0xff, px(i + 1) & 0xff, px(i + 2) & 0xff)
  private def shot(img: Option[RgbImage], w: Int): Shot = img match
    case Some(i) => try Shot(i.w, i.depth, i.toRgbData, w) finally i.close()
    case None    => throw AssertionError("cannot read the pixels back")

  override def selfTest(): Unit =
    import _root_.fltktest.OffscreenTest as P
    val win = Find.window
    val ob  = P.osBox
    assert(win.label == "Offscreen demo" && win.w == 512 && ob.box.x == 5 && ob.box.w == 502, s"${win.label} ${ob.box.w}")
    App.flush()
    assert(ob.hasOscr && ob.offscW == 1000 && ob.offscH == 1000, "no offscreen after the first draw")
    val oscr = ob.oscr.nn

    // the timer draws lines: wait for a few
    val before = ob.iters
    val deadline = System.nanoTime() + 2_000_000_000L
    while ob.iters < before + 3 && System.nanoTime() < deadline do App.waitFor(0.05)
    assert(ob.iters >= before + 3, s"the timer drew ${ob.iters - before} lines")

    // after 300 lines: cleared to white, then lines in colors from 56 to 255
    ob.iters = P.NumIterations + 1
    ob.oscrDrawing()
    assert(ob.iters == 1, s"iters ${ob.iters}")
    for _ <- 1 to 19 do ob.oscrDrawing()
    val off = shot(Draw.captureOffscreen(oscr, 1000, 1000), 1000)
    val n = off.px.length / off.depth
    val packed = Array.tabulate(n)(i => (off.px(i * off.depth) & 0xff) << 16 | (off.px(i * off.depth + 1) & 0xff) << 8 | (off.px(i * off.depth + 2) & 0xff))
    def rgb(p: Int) = Rgb(p >> 16, (p >> 8) & 0xff, p & 0xff)
    val whites = packed.count(_ == 0xffffff)
    assert(whites > n * 7 / 10, s"$whites of $n pixels white: not cleared")
    // Line edges are antialiased into the white and into each other, and with cairo (X11) a long
    // edge can put hundreds of pixels in one blended color. Antialiasing is at most a pixel wide,
    // so an edge pixel's neighbours across the edge are covered more, or less, than itself; a
    // pixel whose 8 neighbours all have its color is inside a line, and must be a map color.
    val (iw, ih) = (off.iw, n / off.iw)
    val inside = scala.collection.mutable.HashMap.empty[Int, Int]
    for y <- 1 until ih - 1; x <- 1 until iw - 1 do
      val c = packed(y * iw + x)
      if c != 0xffffff && (-1 to 1).forall(dy => (-1 to 1).forall(dx => packed((y + dy) * iw + x + dx) == c)) then
        inside(c) = inside.getOrElse(c, 0) + 1
    val mapColors = (56 to 255).map { i => val (r, g, b) = Color(i).toRgb; Rgb(r, g, b) }.toSet
    val lineColors = inside.filter(_._2 >= 20).keySet.map(rgb)
    assert(lineColors.nonEmpty, s"no line is wider than 2 pixels: ${inside.toSeq.sortBy(-_._2).take(5)}")
    assert(lineColors.forall(mapColors.contains), s"line colors not from the map: ${lineColors.filterNot(mapColors.contains).take(5)}")

    // the box shows the offscreen from the page position: a red square drawn
    // into it at (pageX + 100, pageY + 50) appears at (100, 50) in the box
    oscr.drawing { Draw.rectfWithColor(ob.pageX + 100, ob.pageY + 50, 20, 20, Color.Red) }
    ob.box.redraw()
    App.flush()
    val box = shot(Draw.captureWindowPart(win, ob.box.x, ob.box.y, 200, 100), 200)
    assert(box(110, 60) == Rgb(255, 0, 0), s"box at (110, 60) is ${box(110, 60)}")
    assert(box(90, 60) != Rgb(255, 0, 0), "red left of the square")

    // dragging: the page moves against the mouse, within -box size .. offscreen size
    val (px0, py0) = (ob.pageX, ob.pageY)
    ob.pushAt(100, 100)
    ob.dragTo(90, 80)
    assert(ob.pageX == px0 + 10 && ob.pageY == py0 + 20, s"page ${ob.pageX}, ${ob.pageY}")
    ob.dragTo(-5000, 100)
    assert(ob.pageX == 1000 && ob.pageY == py0, s"page ${ob.pageX}, ${ob.pageY}")
    ob.dragTo(5000, 5000)
    assert(ob.pageX == -502 && ob.pageY == -502, s"page ${ob.pageX}, ${ob.pageY}")
    // back as it starts, for the screenshot
    ob.iters = P.NumIterations + 1 // without the red square
    for _ <- 1 to 30 do ob.oscrDrawing()
    ob.pageX = (1000 - 512) / 2
    ob.pageY = (1000 - 512) / 2
    ob.box.redraw()
