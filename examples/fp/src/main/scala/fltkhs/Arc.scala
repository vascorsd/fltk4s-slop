// Ported from fltkhs `c-examples/arc.c`
//   https://github.com/deech/fltkhs/blob/71af56f7194946a495e0d9d6457470f97988f754/c-examples/arc.c
//   Copyright (c) 2013 Aditya Siram. MIT: examples/upstream/licenses/fltkhs-MIT.txt
// which was itself ported from FLTK `test/arc.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/arc.cxx
//   Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltkhs/Arc.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltkhs

import cats.effect.{IO, Resource}
import cats.syntax.all.*
import scala.util.Using

import fltk.effect.*
import fltk.{Draw, ImageSurface}
import harness.{Check, Mvu}

/** fltkhs c-examples/arc.c (MIT, (c) 2013 Aditya Siram; after FLTK's
  * test/arc.cxx): a custom widget drawing a complex polygon with arcs,
  * driven by sliders. The model is the six arguments; the view hands them to
  * the draw hook (GUI-thread state) and redraws.
  */
object Arc extends harness.FpExample:
  def name    = "fltkhs/arc"
  def mirrors = Some("examples/upstream/src/main/scala/fltkhs/Arc.scala")

  val init  = Vector[Double](140, 140, 50, 0, 360, 0)
  val names = Seq("X", "Y", "R", "start", "end", "rotate")

  def draw(args: Vector[Double])(w: fltk.Widget): Unit =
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

  final case class Ui(win: Widget[fltk.DoubleWindow], d: Widget[fltk.CustomWidget], sliders: Seq[Widget[fltk.HorValueSlider]], mvu: Mvu[Vector[Double]])

  def ui(gui: Gui): Resource[IO, Ui] =
    var shown = init // GUI thread: the arguments the hook draws
    for
      win     <- gui.window(fltk.DoubleWindow(300, 500, ""))
      d       <- win.child { val d = fltk.CustomWidget(10, 10, 280, 280); d.draw(w => draw(shown)(w), superDraw = false); d }
      sliders <- (0 until 6).toList.traverse { n =>
                   win.child {
                     val s = fltk.HorValueSlider(50, 300 + 25 * n, 240, 25, names(n))
                     if n < 3 then { s.minimum = 0; s.maximum = 300 }
                     else if n == 5 then { s.minimum = 0; s.maximum = 360 }
                     else { s.minimum = -360; s.maximum = 360 }
                     s.setStep(1)
                     s.value = init(n)
                     s.align = Align.Left
                     s
                   }
                 }
      _       <- Resource.eval(win.show)
      moves   <- sliders.zipWithIndex.traverse((s, n) => s.subscribeCallbacks(x => (n, x.value)))
      mvu     <- Mvu(init, moves.reduce(_ merge _))((args, m) => args.updated(m._1, m._2)) { (_, args) =>
                   d.exec { w => shown = args; w.redraw() }
                 }
    yield Ui(win, d, sliders, mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.mvu.failed).void

  /** (r, g, b) at widget-relative (x, y), drawn offscreen. */
  def pixelAt(d: Widget[fltk.CustomWidget], x: Int, y: Int): IO[(Int, Int, Int)] =
    d.exec { d =>
      Using.resource(ImageSurface(d.w, d.h)) { surf =>
        surf.draw(d)
        Using.resource(surf.image()) { img =>
          val px = img.toRgbData
          val i  = (y * img.w + x) * 3
          (px(i) & 0xff, px(i + 1) & 0xff, px(i + 2) & 0xff)
        }
      }
    }

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      // inside the ring (between radius 20 and 50): white; the hole: background
      p    <- pixelAt(d, 140 + 35, 140)
      _    <- Check(p == (255, 255, 255), s"ring is $p")
      p    <- pixelAt(d, 140, 140)
      _    <- Check(p != (255, 255, 255), "the hole is filled")
      // a slider drives the drawing: radius 30 leaves (175, 140) outside the ring
      args <- mvu.after(sliders(2).exec { s => s.value = 30; s.doCallback() })
      _    <- Check(args(2) == 30, s"R is ${args(2)}")
      p    <- pixelAt(d, 140 + 35, 140)
      _    <- Check(p != (255, 255, 255), "radius change not drawn")
    yield ()
