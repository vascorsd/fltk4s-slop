package fltktest

import fltk.*
import harness.Find

/** Checks [[Mandelbrot]] from outside: the window and its widgets; the
  * labels; the computed image, byte for byte, against the original code
  * (its computing loop and `get_color`, compiled against FLTK 1.4.5, gave
  * the hashes below) in gray, in color, with other sliders, as a Julia set
  * and after resizing; what is drawn on the screen; zooming in and out
  * with the mouse; the inputs; the Julia window from a right click. It
  * never presses Ctrl-P (print) and never closes the window (which exits).
  * cfltk can't set event data, so the mouse goes through the area's own
  * functions.
  */
object MandelbrotCheck extends harness.Example:
  def source = harness.Source.fltk("test/mandelbrot.cxx")
  def run(): Unit = _root_.fltktest.Mandelbrot.main(Array.empty)
  // several full images, computed and drawn a line per idle call
  override def minSmokeSeconds: Double = 20

  /** FNV-1a, as the reference program computed it. */
  def fnv(b: Array[Byte]): Long =
    var h = 0x811c9dc5L
    for x <- b do h = ((h ^ (x & 0xff)) * 16777619L) & 0xffffffffL
    h

  override def selfTest(): Unit =
    import _root_.fltktest.Mandelbrot as P
    val win = P.mbrot.window
    val d   = P.mbrot.d
    def geom(w: Widget) = (w.x, w.y, w.w, w.h)
    def labels(dw: P.DrawingWindow) = (dw.xInput.value, dw.yInput.value, dw.wInput.value)
    /** Lets the idle work finish: every line computed and drawn. */
    def settle(): Unit =
      val until = System.nanoTime() + 8_000_000_000L
      while !(P.idleDone && d.nextline == d.H && d.drawn == d.H &&
          (P.jbrot.d == null || !P.jbrot.window.visible || (P.jbrot.d.nextline == P.jbrot.d.H && P.jbrot.d.drawn == P.jbrot.d.H)))
        && System.nanoTime() < until do App.waitFor(0.001)
      assert(P.idleDone, s"line 40: not done: ${d.nextline}/${d.drawn}/${d.H}")
    def image(a: P.DrawingArea) = { settle(); fnv(a.buffer) }

    // the window and its widgets
    assert(win.w == 450 && win.h == 520 && win.label == "mandelbrot", "line 44")
    assert(geom(d.box) == (20, 80, 410, 430) && d.box.box == BoxType.DownBox && d.box.color == Color(0), "line 45")
    assert(d.box.selectionColor == Color(47), "line 46")
    val ins = List(P.mbrot.xInput, P.mbrot.yInput, P.mbrot.wInput)
    assert(ins.map(i => (i.label, geom(i))) == List(("x:", (30, 15, 125, 30)), ("y:", (175, 15, 125, 30)), ("w:", (325, 15, 105, 30))), "line 48")
    assert(ins.forall(i => i.box == BoxType.ThinDownBox && i.color == Color(48) && i.selectionColor == Color(7)), "line 49")
    assert(ins.forall(i => i.labelFont == Font.TimesBoldItalic && i.labelSize == 16 && i.textFont == Font.TimesBoldItalic && i.textSize == 12), "line 50")
    assert(ins.forall(_.when == (CallbackTrigger.EnterKey | CallbackTrigger.Release)), "line 51")
    val (bs, is) = (P.mbrot.brightnessSlider, P.mbrot.iterationsSlider)
    assert(geom(bs) == (80, 50, 160, 15) && geom(is) == (80, 65, 160, 15) && bs.label == "brightness:" && is.label == "iterations:", "line 53")
    for s <- List(bs, is) do
      assert(s.box == BoxType.ThinDownBox && s.sliderBox == BoxType.UpBox && s.labelSize == 10 && s.align == Align.Left, "line 55")
      assert(s.step == 1 && math.abs(s.sliderSize - 0.1f) < 1e-6 && s.typeCode == SliderType.Horizontal.code, "line 56")
    assert((bs.minimum, bs.maximum, bs.value) == (0.0, 16.0, 16.0) && (is.minimum, is.maximum, is.value) == (1.0, 14.0, 7.0), "line 57")
    val help = Find.labelled[Frame]("left click: zoom out, drag: zoom in\nright click: Julia set, ctrl-M: mode, ctrl-P: Print")
    assert(geom(help) == (240, 50, 190, 30) && help.labelSize == 8 && help.align == (Align.Right | Align.Inside), "line 59")
    assert(P.printButton.shortcut == (Shortcut.Ctrl | Shortcut('p')) && geom(P.printButton) == (0, 0, 0, 0), "line 60")
    assert(P.colorButton.shortcut == (Shortcut.Ctrl | Shortcut('m')) && geom(P.colorButton) == (0, 0, 0, 0), "line 61")
    assert(P.printButton.parent.exists(_.widgetPtr == win.widgetPtr), "line 62")
    assert(labels(P.mbrot) == ("-0.7500000000", "+0.0000000000", "2.5"), s"line 63: ${labels(P.mbrot)}")

    // the image, in gray: the box's border taken off (FL_DOWN_BOX: 2 pixels a side)
    val gray = image(d)
    assert(d.W == 406 && d.H == 426 && !d.useColors && d.iterations == 128 && d.brightness == 16, s"line 67: ${d.W} ${d.H}")
    assert(gray == 4105762229L, s"line 68: $gray")
    // and on the screen, each line in its place: the capture matches the
    // buffer best where it should, not a couple of lines or pixels off
    // (through the display's color profile, so not exactly)
    Draw.captureWindowPart(win, d.box.x + 2, d.box.y + 2, d.W, d.H).foreach { img =>
      try
        val px = img.toRgbData
        val bpp = px.length / (img.w * img.h)
        def shown(xx: Int, yy: Int) = px(((yy * img.h / d.H) * img.w + xx * img.w / d.W) * bpp) & 0xff
        def err(ox: Int, oy: Int) =
          val ds = for yy <- 10 until d.H - 10 by 3; xx <- 10 until d.W - 10 by 3
            yield math.abs(shown(xx, yy) - (d.buffer((yy + oy) * d.W + xx + ox) & 0xff))
          ds.sum.toDouble / ds.size
        val e = err(0, 0)
        val others = List((0, 2), (0, -2), (2, 0), (-2, 0)).map(err)
        assert(e < 12 && others.forall(_ > e + 1), s"line 83: $e vs $others")
      finally img.close()
    }

    // the sliders: iterations 2^5, brightness 3; then back
    is.value = 5; is.doCallback()
    bs.value = 3; bs.doCallback()
    assert(d.iterations == 32 && d.brightness == 3 && image(d) == 3263706952L, "line 90")
    is.value = 7; is.doCallback()
    bs.value = 16; bs.doCallback()
    assert(image(d) == gray, "line 93")

    // Ctrl-M: color (the gray brightness stays), and back
    P.colorButton.doCallback()
    assert(d.useColors && d.buffer == null, "line 97")
    assert(image(d) == 741491252L && d.buffer.length == 406 * 426 * 3, "line 98")
    P.colorButton.doCallback()
    assert(!d.useColors && image(d) == gray, "line 100")

    // zooming: a click doubles the width, up to the start; a box zooms in
    // on it; a box of 3 pixels or less does nothing
    d.push(200, 300, 1); d.release()
    assert(d.scale == 2.5 && d.X == -.75 && d.Y == 0, "line 105")
    d.push(100, 200, 1); d.drag(300, 350); d.release()
    assert((d.sx, d.sy, d.sw, d.sh) == (100, 200, 200, 150), "line 107")
    val (zx, zy, zs) = (-.75 + (100 + 100 - 20 - 203) * 2.5 / 406, (-200 - 75 + 80 + 213) * 2.5 / 406, 200 * 2.5 / 406)
    assert(d.X == zx && d.Y == zy && d.scale == zs, s"line 109: ${d.X} ${d.Y} ${d.scale}")
    assert(labels(P.mbrot) == ("-0.8916256158", "+0.1108374384", "1.2"), s"line 110: ${labels(P.mbrot)}")
    d.push(100, 200, 1); d.drag(103, 300); d.release()
    assert(d.X == zx && d.scale == zs, "line 112")
    d.push(300, 300, 1); d.release()
    assert(d.scale == 2 * zs && d.X == zx && labels(P.mbrot)._3 == "2.5", s"line 114: ${labels(P.mbrot)}")
    d.push(300, 300, 1); d.release()
    assert(d.scale == 2.5 && d.X == -.75 && d.Y == 0, "line 116")
    // the press is kept inside the area
    d.push(0, 600, 1); d.drag(5000, -40); d.release()
    assert((d.sx, d.sy, d.sw, d.sh) == (20, 80, 409, 429), s"line 119: ${(d.sx, d.sy, d.sw, d.sh)}")
    d.push(300, 300, 1); d.release(); d.push(300, 300, 1); d.release()
    assert(d.scale == 2.5 && d.X == -.75 && image(d) == gray, "line 121")

    // zooming out to exactly the start's width starts over too
    Find.enter(P.mbrot.xInput, "0.1")
    Find.enter(P.mbrot.wInput, "1.25")
    d.push(300, 300, 1); d.release()
    assert(d.scale == 2.5 && d.X == -.75, "line 127")

    // the inputs set the view (C's atof: no number reads as 0)
    Find.enter(P.mbrot.xInput, "0.25")
    assert(d.X == 0.25 && d.nextline < d.H, "line 131")
    Find.enter(P.mbrot.xInput, "abc")
    Find.enter(P.mbrot.wInput, "1e-1x")
    assert(d.X == 0 && d.scale == 0.1, "line 134")
    Find.enter(P.mbrot.xInput, "-.75")
    Find.enter(P.mbrot.wInput, "2.5")
    assert(image(d) == gray, "line 137")

    // a right click: the Julia set at that point, in a second window
    assert(P.jbrot.d == null, "line 140")
    d.push(100, 300, 3); d.release()
    val j = P.jbrot
    assert(j.d != null && j.window.shown && j.d.julia && j.window.label == "Julia -1.5073892 -0.0431034", s"line 143: ${j.window.label}")
    assert(j.d.X == 0 && j.d.Y == 0 && j.d.scale == 4 && labels(j) == ("+0.0000000000", "+0.0000000000", "4"), "line 144")
    assert(j.d.jX == -.75 + (100 - 20 - 203) * 2.5 / 406 && j.d.jY == (213 - 300 + 80) * 2.5 / 406, "line 145")
    // as in the original, its first line is computed before the window is
    // first drawn, while its size still counts the box's border: the buffer
    // is 410 x 430 (FINDINGS §12)
    settle()
    assert(j.d.buffer.length == 410 * 430 && j.d.W == 406 && j.d.H == 426, s"line 150: ${j.d.buffer.length}")
    j.d.jX = -0.8; j.d.jY = 0.156; j.d.newBuffer()
    assert(image(j.d) == 3514321994L && j.d.buffer.length == 406 * 426, "line 152")
    // a click on it zooms out to the start; a right click there does nothing
    j.d.push(200, 200, 1); j.d.release()
    assert(j.d.scale == 4 && j.d.X == 0 && j.d.Y == 0, "line 155")
    j.d.push(200, 200, 3); j.d.release()
    assert(j.d.jX == -0.8 && j.window.label == "Julia -1.5073892 -0.0431034", "line 157")
    // Ctrl-M switches both
    P.colorButton.doCallback()
    assert(d.useColors && j.d.useColors, "line 160")
    P.colorButton.doCallback()
    assert(!d.useColors && !j.d.useColors, "line 162")
    j.window.hide()
    settle()

    // resizing: the area takes the change and starts over at its new size
    win.resize(win.x, win.y, 240, 310)
    App.waitFor(0.05)
    assert(geom(d.box) == (20, 80, 200, 220) && d.W == 196 && d.H == 216, s"line 169: ${geom(d.box)} ${d.W} ${d.H}")
    assert(image(d) == 3457273280L, "line 170")
    win.resize(win.x, win.y, 450, 520)
    assert(image(d) == gray, "line 172")
