package fltkhs

import fltk.*
import harness.Find

/** Checks [[Clock]] from outside: a square and a round clock, and the
  * square one follows its window's size.
  */
object ClockCheck extends harness.Example:
  def source = harness.Source.fltkhsDemos("src/Examples/clock.hs")
  def run(): Unit = _root_.fltkhs.Clock.main(Array.empty)

  override def selfTest(): Unit =
    def window(label: String) = App.windows.find(_.label == label).getOrElse(throw AssertionError(s"no window '$label'"))
    def clockIn(w: WindowExt) = w.children.collectFirst { case c: fltk.Clock => c }.getOrElse(throw AssertionError(s"no clock in '${w.label}'"))
    val w1 = window("clock")
    val c1 = clockIn(w1)
    val c2 = clockIn(window("Rounded Clock"))
    assert(c2.typeCode == ClockType.Round.code && c1.typeCode == ClockType.Square.code)
    assert(w1.xclass == "Fl_Clock")
    w1.resize(w1.x, w1.y, 300, 260)
    assert(c1.w == 300 && c1.h == 260, s"clock ${c1.w}x${c1.h} after resize")
