// Ported from fltkhs-demos `src/Examples/clock.hs`
//   https://github.com/deech/fltkhs-demos/blob/64ed6dfd281d309535ea94d6396c0260395b37d0/src/Examples/clock.hs
//   Copyright (c) 2015 Aditya Siram. MIT: examples/upstream/licenses/fltkhs-demos-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltkhs/Clock.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltkhs

import cats.effect.{IO, Resource}

import fltk.effect.*

/** fltkhs-demos src/Examples/clock.hs (MIT, Aditya Siram), after FLTK's
  * test/clock.cxx: a square and a round clock in two resizable windows.
  * FLTK's clocks tick by themselves: nothing to program.
  */
object Clock extends harness.FpExample:
  def name    = "fltkhs/clock"
  def mirrors = Some("examples/upstream/src/main/scala/fltkhs/Clock.scala")

  final case class Ui(w1: Widget[fltk.DoubleWindow], w2: Widget[fltk.DoubleWindow], c1: Widget[fltk.Clock], c2: Widget[fltk.Clock])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      w1 <- gui.window(fltk.DoubleWindow(220, 220, "clock"))
      c1 <- w1.child(fltk.Clock(0, 0, 220, 220))
      _  <- Resource.eval(w1.exec(_.resizable(c1.core)))
      w2 <- gui.window(fltk.DoubleWindow(220, 220, "Rounded Clock"))
      c2 <- w2.child(fltk.Clock(0, 0, 220, 220).withType(fltk.ClockType.Round.code))
      _  <- Resource.eval(gui.exec {
              w2.core.resizable(c2.core)
              w1.core.xclass = "Fl_Clock"
              w2.core.xclass = "Fl_Clock"
            })
      _  <- Resource.eval(w1.show >> w2.show)
    yield Ui(w1, w2, c1, c2)

  // As in FLTK, the program ends when both windows are closed.
  def awaitDone(ui: Ui): IO[Unit] = IO.both(ui.w1.closeRequested >> ui.w1.hide, ui.w2.closeRequested >> ui.w2.hide).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    gui.exec {
      import fltk.ClockType
      assert(c2.core.typeCode == ClockType.Round.code && c1.core.typeCode == ClockType.Square.code)
      assert(w1.core.xclass == "Fl_Clock")
      val w = w1.core
      w.resize(w.x, w.y, 300, 260)
      assert(c1.core.w == 300 && c1.core.h == 260, s"clock ${c1.core.w}x${c1.core.h} after resize")
    }
