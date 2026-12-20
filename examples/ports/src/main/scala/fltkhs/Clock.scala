// Ported from fltkhs-demos `src/Examples/clock.hs`
//   https://github.com/deech/fltkhs-demos/blob/64ed6dfd281d309535ea94d6396c0260395b37d0/src/Examples/clock.hs
//   Copyright (c) 2015 Aditya Siram. MIT: examples/ports/licenses/fltkhs-demos-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkhs

import fltk.*

/** fltkhs-demos src/Examples/clock.hs (MIT, Aditya Siram), after FLTK's
  * test/clock.cxx: a square and a round clock in two resizable windows.
  */
object Clock:
  def main(args: Array[String]): Unit =
    val w1 = DoubleWindow(220, 220, "clock")
    val c1 = fltk.Clock(0, 0, 220, 220)
    w1.resizable(c1)
    w1.end()
    val w2 = DoubleWindow(220, 220, "Rounded Clock")
    val c2 = fltk.Clock(0, 0, 220, 220).withType(ClockType.Round.code)
    w2.resizable(c2)
    w2.end()
    w1.xclass = "Fl_Clock"
    w2.xclass = "Fl_Clock"
    w1.show()
    w2.show()
    App.run()
