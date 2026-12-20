// Ported from fltkhs `c-examples/curve.c`
//   https://github.com/deech/fltkhs/blob/71af56f7194946a495e0d9d6457470f97988f754/c-examples/curve.c
//   Copyright (c) 2013 Aditya Siram. MIT: examples/upstream/licenses/fltkhs-MIT.txt
// which was itself ported from FLTK `test/curve.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/curve.cxx
//   Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltkhs/Curve.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltkhs

import cats.effect.{IO, Resource}
import cats.syntax.all.*
import scala.util.Using

import fltk.effect.*
import fltk.{Draw, ImageSurface}
import harness.{Check, Mvu}

/** fltkhs c-examples/curve.c (MIT, (c) 2013 Aditya Siram; after FLTK's
  * test/curve.cxx): a Bezier curve, filled or as points, with its control
  * polygon, driven by sliders. The model is the arguments and the points
  * flag; the view hands it to the draw hook (GUI-thread state) and redraws.
  */
object Curve extends harness.FpExample:
  def name    = "fltkhs/curve"
  def mirrors = Some("examples/upstream/src/main/scala/fltkhs/Curve.scala")

  final case class Model(args: Vector[Double], points: Boolean)
  val init  = Model(Vector[Double](20, 20, 50, 200, 100, 20, 200, 200, 0), points = false)
  val names = Seq("X0", "Y0", "X1", "Y1", "X2", "Y2", "X3", "Y3", "rotate")

  enum Msg:
    case Arg(n: Int, value: Double)
    case Points(on: Boolean)

  def update(m: Model, msg: Msg): Model = msg match
    case Msg.Arg(n, v)  => m.copy(args = m.args.updated(n, v))
    case Msg.Points(on) => m.copy(points = on)

  def draw(m: Model)(w: fltk.Widget): Unit =
    val (args, points) = (m.args, m.points)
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

  final case class Ui(win: Widget[fltk.DoubleWindow], d: Widget[fltk.CustomWidget], toggle: Widget[fltk.ToggleButton], mvu: Mvu[Model])

  def ui(gui: Gui): Resource[IO, Ui] =
    var shown = init // GUI thread: what the hook draws
    for
      win     <- gui.window(fltk.DoubleWindow(300, 555, ""))
      d       <- win.child { val d = fltk.CustomWidget(10, 10, 280, 280); d.draw(w => draw(shown)(w), superDraw = false); d }
      sliders <- (0 until 9).toList.traverse { n =>
                   win.child {
                     val s = fltk.HorValueSlider(50, 300 + 25 * n, 240, 25, names(n))
                     s.minimum = 0; s.maximum = 280
                     if n == 8 then s.maximum = 360
                     s.setStep(1)
                     s.value = init.args(n)
                     s.align = Align.Left
                     s
                   }
                 }
      toggle  <- win.child(fltk.ToggleButton(50, 300 + 25 * 9, 50, 25, "points"))
      _       <- Resource.eval(win.show)
      moves   <- sliders.zipWithIndex.traverse((s, n) => s.subscribeCallbacks(x => Msg.Arg(n, x.value)))
      toggles <- toggle.subscribeCallbacks(t => Msg.Points(t.value))
      mvu     <- Mvu(init, moves.reduce(_ merge _).merge(toggles))(update) { (_, m) =>
                   d.exec { w => shown = m; w.redraw() }
                 }
    yield Ui(win, d, toggle, mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.mvu.failed).void

  /** How many pixels of each colour the widget has, drawn offscreen. */
  def colours(d: Widget[fltk.CustomWidget]): IO[Map[(Int, Int, Int), Int]] =
    d.exec { d =>
      Using.resource(ImageSurface(d.w, d.h)) { surf =>
        surf.draw(d)
        Using.resource(surf.image())(_.toRgbData.grouped(3).map(p => (p(0) & 0xff, p(1) & 0xff, p(2) & 0xff)).toSeq.groupMapReduce(identity)(_ => 1)(_ + _))
      }
    }

  // lines are antialiased on some platforms: count colours loosely
  private def reddish(m: Map[(Int, Int, Int), Int]) = m.collect { case ((r, g, b), n) if r > 150 && g < 100 && b < 100 => n }.sum
  private def white(m: Map[(Int, Int, Int), Int])   = m.collect { case ((r, g, b), n) if r > 240 && g > 240 && b > 240 => n }.sum

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      filled <- colours(d)
      _      <- Check(reddish(filled) > 50, s"no red curve: ${filled.toSeq.sortBy(-_._2).take(6)}")
      _      <- Check(white(filled) > 1000, "curve not filled")
      m      <- mvu.after(toggle.exec { t => t.value = true; t.doCallback() })
      _      <- Check(m.points, "toggle didn't switch to points")
      dotted <- colours(d)
      _      <- Check(reddish(dotted) == 0 && white(dotted) < white(filled), "points mode still fills / draws red")
    yield ()
