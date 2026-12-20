// Ported from fltkhs `c-examples/curve.c`
//   https://github.com/deech/fltkhs/blob/71af56f7194946a495e0d9d6457470f97988f754/c-examples/curve.c
//   Copyright (c) 2013 Aditya Siram. MIT: examples/upstream/licenses/fltkhs-MIT.txt
// which was itself ported from FLTK `test/curve.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/curve.cxx
//   Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkhs

import scala.util.Using

import fltk.*

/** fltkhs c-examples/curve.c (MIT, (c) 2013 Aditya Siram; after FLTK's
  * test/curve.cxx): a Bezier curve, filled or as points, with its control
  * polygon, driven by sliders.
  */
object Curve extends harness.Example:
  def source = harness.Source.fltkhs("c-examples/curve.c", harness.Source.fltk("test/curve.cxx"))

  val args  = Array[Double](20, 20, 50, 200, 100, 20, 200, 200, 0)
  val names = Seq("X0", "Y0", "X1", "Y1", "X2", "Y2", "X3", "Y3", "rotate")
  var points = false

  private var d: CustomWidget              = null
  private var sliders: Seq[HorValueSlider] = Nil
  private var toggle: ToggleButton         = null

  def draw(w: Widget): Unit =
    Draw.clipped(w.x, w.y, w.w, w.h) {
      Draw.setDrawColor(Color.Dark3)
      Draw.rectf(w.x, w.y, w.w, w.h)
      Draw.withMatrix {
        if args(8) != 0 then
          Draw.translate(w.x + w.w / 2.0, w.y + w.h / 2.0)
          Draw.rotate(args(8))
          Draw.translate(-(w.x + w.w / 2.0), -(w.y + w.h / 2.0))
        Draw.translate(w.x, w.y)
        if !points then
          Draw.setDrawColor(Color.White)
          Draw.beginComplexPolygon()
          Draw.curve(args(0), args(1), args(2), args(3), args(4), args(5), args(6), args(7))
          Draw.endComplexPolygon()
        Draw.setDrawColor(Color.Black)
        Draw.beginLine()
        Draw.vertex(args(0), args(1))
        Draw.vertex(args(2), args(3))
        Draw.vertex(args(4), args(5))
        Draw.vertex(args(6), args(7))
        Draw.endLine()
        Draw.setDrawColor(if points then Color.White else Color.Red)
        if points then Draw.beginPoints() else Draw.beginLine()
        Draw.curve(args(0), args(1), args(2), args(3), args(4), args(5), args(6), args(7))
        if points then Draw.endPoints() else Draw.endLine()
      }
    }

  def run(): Unit =
    val window = DoubleWindow(300, 555, "")
    d = CustomWidget(10, 10, 280, 280)
    d.draw(draw, superDraw = false)
    var y = 300
    sliders = for n <- 0 until 9 yield
      val s = HorValueSlider(50, y, 240, 25, names(n))
      y += 25
      s.minimum = 0; s.maximum = 280
      if n == 8 then s.maximum = 360
      s.setStep(1)
      s.value = args(n)
      s.align = Align.Left
      s.setCallback { s => args(n) = s.value; d.redraw() }
      s
    toggle = ToggleButton(50, y, 50, 25, "points")
    toggle.setCallback { t => points = t.value; d.redraw() }
    window.end()
    window.show()
    App.run()

  /** How many pixels of each colour the widget has, drawn offscreen. */
  def colours(): Map[(Int, Int, Int), Int] =
    Using.resource(ImageSurface(d.w, d.h)) { surf =>
      surf.draw(d)
      Using.resource(surf.image())(_.toRgbData.grouped(3).map(p => (p(0) & 0xff, p(1) & 0xff, p(2) & 0xff)).toSeq.groupMapReduce(identity)(_ => 1)(_ + _))
    }

  // lines are antialiased on some platforms: count colours loosely
  private def reddish(m: Map[(Int, Int, Int), Int]) = m.collect { case ((r, g, b), n) if r > 150 && g < 100 && b < 100 => n }.sum
  private def white(m: Map[(Int, Int, Int), Int])   = m.collect { case ((r, g, b), n) if r > 240 && g > 240 && b > 240 => n }.sum

  override def selfTest(): Unit =
    val filled = colours()
    assert(reddish(filled) > 50, s"no red curve: ${filled.toSeq.sortBy(-_._2).take(6)}")
    assert(white(filled) > 1000, "curve not filled")
    toggle.value = true
    toggle.doCallback()
    assert(points, "toggle didn't switch to points")
    val dotted = colours()
    assert(reddish(dotted) == 0 && white(dotted) < white(filled), "points mode still fills / draws red")
