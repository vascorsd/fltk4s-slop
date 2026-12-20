// Ported from fltkhs `c-examples/arc.c`
//   https://github.com/deech/fltkhs/blob/71af56f7194946a495e0d9d6457470f97988f754/c-examples/arc.c
//   Copyright (c) 2013 Aditya Siram. MIT: examples/ports/licenses/fltkhs-MIT.txt
// which was itself ported from FLTK `test/arc.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/arc.cxx
//   Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkhs

import fltk.*

/** fltkhs c-examples/arc.c (MIT, (c) 2013 Aditya Siram; after FLTK's
  * test/arc.cxx): a custom widget drawing a complex polygon with arcs,
  * driven by sliders.
  */
object Arc:
  val args  = Array[Double](140, 140, 50, 0, 360, 0)
  val names = Seq("X", "Y", "R", "start", "end", "rotate")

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

  def main(argv: Array[String]): Unit =
    val window = DoubleWindow(300, 500, "")
    val d      = CustomWidget(10, 10, 280, 280)
    d.draw(draw, superDraw = false)
    var y = 300
    for n <- 0 until 6 do
      val s = HorValueSlider(50, y, 240, 25, names(n))
      y += 25
      if n < 3 then { s.minimum = 0; s.maximum = 300 }
      else if n == 5 then { s.minimum = 0; s.maximum = 360 }
      else { s.minimum = -360; s.maximum = 360 }
      s.setStep(1)
      s.value = args(n)
      s.align = Align.Left
      s.setCallback { s => args(n) = s.value; d.redraw() }
    window.end()
    window.show()
    App.run()
