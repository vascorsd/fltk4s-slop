// Ported from fltkhs `c-examples/arc.c`
//   https://github.com/deech/fltkhs/blob/71af56f7194946a495e0d9d6457470f97988f754/c-examples/arc.c
//   Copyright (c) 2013 Aditya Siram. MIT: examples/upstream/licenses/fltkhs-MIT.txt
// which was itself ported from FLTK `test/arc.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/arc.cxx
//   Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkhs

import scala.util.Using

import fltk.*

/** fltkhs c-examples/arc.c (MIT, (c) 2013 Aditya Siram; after FLTK's
  * test/arc.cxx): a custom widget drawing a complex polygon with arcs,
  * driven by sliders.
  */
object Arc extends harness.Example:
  def source = harness.Source.fltkhs("c-examples/arc.c", harness.Source.fltk("test/arc.cxx"))

  val args  = Array[Double](140, 140, 50, 0, 360, 0)
  val names = Seq("X", "Y", "R", "start", "end", "rotate")

  private var d: CustomWidget              = null
  private var sliders: Seq[HorValueSlider] = Nil

  def draw(w: Widget): Unit =
    Draw.clipped(w.x, w.y, w.w, w.h) {
      Draw.setDrawColor(Color.Dark3)
      Draw.rectf(w.x, w.y, w.w, w.h)
      Draw.withMatrix {
        if args(5) != 0 then
          Draw.translate(w.x + w.w / 2.0, w.y + w.h / 2.0)
          Draw.rotate(args(5))
          Draw.translate(-(w.x + w.w / 2.0), -(w.y + w.h / 2.0))
        Draw.setDrawColor(Color.White)
        Draw.translate(w.x, w.y)
        Draw.beginComplexPolygon()
        Draw.arc2(args(0), args(1), args(2), args(3), args(4))
        Draw.gap()
        Draw.arc2(140, 140, 20, 0, -360)
        Draw.endComplexPolygon()
        Draw.setDrawColor(Color.Red)
        Draw.beginLine()
        Draw.arc2(args(0), args(1), args(2), args(3), args(4))
        Draw.endLine()
      }
    }

  def run(): Unit =
    val window = DoubleWindow(300, 500, "")
    d = CustomWidget(10, 10, 280, 280)
    d.draw(draw, superDraw = false)
    var y = 300
    sliders = for n <- 0 until 6 yield
      val s = HorValueSlider(50, y, 240, 25, names(n))
      y += 25
      if n < 3 then { s.minimum = 0; s.maximum = 300 }
      else if n == 5 then { s.minimum = 0; s.maximum = 360 }
      else { s.minimum = -360; s.maximum = 360 }
      s.setStep(1)
      s.value = args(n)
      s.align = Align.Left
      s.setCallback { s => args(n) = s.value; d.redraw() }
      s
    window.end()
    window.show()
    App.run()

  /** (r, g, b) at widget-relative (x, y), drawn offscreen. */
  def pixelAt(x: Int, y: Int): (Int, Int, Int) =
    Using.resource(ImageSurface(d.w, d.h)) { surf =>
      surf.draw(d)
      Using.resource(surf.image()) { img =>
        val px = img.toRgbData
        val i  = (y * img.w + x) * 3
        (px(i) & 0xff, px(i + 1) & 0xff, px(i + 2) & 0xff)
      }
    }

  override def selfTest(): Unit =
    // inside the ring (between radius 20 and 50): white; the hole: background
    assert(pixelAt(140 + 35, 140) == (255, 255, 255), s"ring is ${pixelAt(175, 140)}")
    assert(pixelAt(140, 140) != (255, 255, 255), "the hole is filled")
    // a slider drives the drawing: radius 30 leaves (175, 140) outside the ring
    sliders(2).value = 30
    sliders(2).doCallback()
    assert(args(2) == 30, s"R is ${args(2)}")
    assert(pixelAt(140 + 35, 140) != (255, 255, 255), "radius change not drawn")
