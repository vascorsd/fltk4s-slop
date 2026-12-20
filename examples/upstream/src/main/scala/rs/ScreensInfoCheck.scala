package rs

import fltk.*
import harness.Find

/** Checks [[ScreensInfo]] from outside: screen 0 and its work area are sane,
  * and the window shows the report, one entry per screen.
  */
object ScreensInfoCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/screens_info.rs")
  def run(): Unit = _root_.rs.ScreensInfo.main(Array.empty)

  override def selfTest(): Unit =
    val s0 = Screen.all.head
    assert(s0.w > 0 && s0.h > 0, s"screen 0 is $s0")
    val (wx, wy, ww, wh) = s0.workArea
    assert(ww > 0 && wh > 0 && ww <= s0.w && wh <= s0.h, s"work area ${s0.workArea} of $s0")
    assert(Screen.xywhAt(s0.x + 1, s0.y + 1) == (s0.x, s0.y, s0.w, s0.h))
    val report = Find.all[MultilineOutput].head.value
    assert(report.contains("For each screen:\n+ ScreenInfo(0,"), report)
    assert(report.startsWith(s"Number of detected screens = ${Screen.count}\n"), report)
