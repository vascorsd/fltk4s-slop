// Ported from fltkhs-demos `src/Examples/clock.hs`
//   https://github.com/deech/fltkhs-demos/blob/64ed6dfd281d309535ea94d6396c0260395b37d0/src/Examples/clock.hs
//   Copyright (c) 2015 Aditya Siram. MIT: examples/upstream/licenses/fltkhs-demos-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkhs

import fltk.*

/** fltkhs-demos src/Examples/clock.hs (MIT, Aditya Siram), after FLTK's
  * test/clock.cxx: a square and a round clock in two resizable windows.
  */
object Clock extends harness.Example:
  def source = harness.Source.fltkhsDemos("src/Examples/clock.hs")

  private var w1: DoubleWindow = null
  private var c1: fltk.Clock   = null
  private var c2: fltk.Clock   = null

  def run(): Unit =
    w1 = DoubleWindow(220, 220, "clock")
    c1 = fltk.Clock(0, 0, 220, 220)
    w1.resizable(c1)
    w1.end()
    val w2 = DoubleWindow(220, 220, "Rounded Clock")
    c2 = fltk.Clock(0, 0, 220, 220).withType(ClockType.Round.code)
    w2.resizable(c2)
    w2.end()
    w1.xclass = "Fl_Clock"
    w2.xclass = "Fl_Clock"
    w1.show()
    w2.show()
    App.run()

  override def selfTest(): Unit =
    assert(c2.typeCode == ClockType.Round.code && c1.typeCode == ClockType.Square.code)
    assert(w1.xclass == "Fl_Clock")
    w1.resize(w1.x, w1.y, 300, 260)
    assert(c1.w == 300 && c1.h == 260, s"clock ${c1.w}x${c1.h} after resize")
