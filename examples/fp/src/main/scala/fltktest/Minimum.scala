// Ported from FLTK `test/minimum.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/minimum.cxx
//   Copyright 1998-2017 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/Minimum.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}

import fltk.effect.*
import fltk.Damage
import harness.Check

/** FLTK test/minimum.cxx: a check of FLTK's minimal update. The slider's
  * label purposely sticks out of it (and isn't erased when it moves); only
  * the slider itself should be redrawn when it changes. No program logic:
  * widgets are resources.
  */
object Minimum extends harness.FpExample:
  def name    = "fltktest/minimum"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/Minimum.scala")

  final case class Ui(window: Widget[fltk.DoubleWindow], box: Frame, s: Widget[fltk.Slider])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      window <- gui.window(fltk.DoubleWindow(400, 320, "minimum")) // argv[0]
      box    <- window.child {
                  val b = fltk.Frame(10, 10, 300, 300,
                    "MINIMUM UPDATE TEST\n" +
                    "\n" +
                    "The slider on the right purposely\n" +
                    "draws outside its boundaries.\n" +
                    "Moving it should leave old copies\n" +
                    "of the label.  These copies should\n" +
                    "*not* be erased by any actions\n" +
                    "other than hiding and showing\n" +
                    "of that portion of the window\n" +
                    "or changing the button that\n" +
                    "intersects them.")
                  b.box = BoxType.EngravedFrame
                  b
                }
      _      <- Resource.eval(window.exec(_.resizable(box.core)))
      s      <- window.child { val s = fltk.Slider(320, 10, 20, 300, "Too_Big_Label"); s.align = Align(0); s }
      _      <- window.button(20, 270, 100, 30, "Button")
      _      <- window.child(fltk.ReturnButton(200, 270, 100, 30, "Button"))
      _      <- Resource.eval(window.show)
    yield Ui(window, box, s)

  def awaitDone(ui: Ui): IO[Unit] = ui.window.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      l <- s.exec(s => (s.align, s.label, s.measureLabel._1, s.w))
      _ <- Check(l._1 == Align(0) && l._2 == "Too_Big_Label")
      // the label (centered, not inside) is wider than the 20 px slider
      _ <- Check(l._3 > l._4, s"label is ${l._3} px wide, slider ${l._4}")
      // moving the slider asks for a partial redraw of the slider only
      // (Fl_Valuator::value_damage: FL_DAMAGE_EXPOSE); the window is only told
      // that a child changed (one GUI-thread step, so that nothing is drawn in between)
      d <- gui.exec {
             window.core.clearDamage()
             s.core.clearDamage()
             s.core.value = 0.7
             (s.core.damage, window.core.damage)
           }
      _ <- Check(d._1.has(Damage.Expose) && !d._1.has(Damage.All) && d._2 == Damage.Child,
             s"slider damage ${d._1.code}, window damage ${d._2.code}")
      // the box is the resizable: it grows with the window
      r <- gui.exec {
             window.core.resize(window.core.x, window.core.y, 500, 420)
             (box.core.w, box.core.h, s.core.x)
           }
      _ <- Check(r == (400, 400, 420), s"box ${r._1}x${r._2}, slider at ${r._3}")
    yield ()
