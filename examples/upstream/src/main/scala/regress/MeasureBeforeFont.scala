package regress

import fltk.*

/** On macOS, FLTK 1.4.5 measured text through a font descriptor that only
  * exists once a font was set (`Fl_Quartz_Graphics_Driver_font.cxx`; fixed on
  * FLTK's master by d2552f83). Measuring before anything was drawn, as layout
  * code does at startup, could crash. The measuring functions of `Draw` now
  * make sure a font is set first. This runs before any window exists.
  */
object MeasureBeforeFont extends harness.Example:
  def source = harness.Source.regression(
    "Draw.width / measure / textExtents before any font is set don't crash",
    harness.Ref("FLTK master d2552f83", "https://github.com/fltk/fltk/commit/d2552f83"),
    harness.Ref("docs/research/fltk-upstream-status.md", "docs/research/fltk-upstream-status.md"),
  )

  private var results = ""

  def run(): Unit =
    val w = Draw.width("hello, world")
    val (mw, mh) = Draw.measure("hello\nworld")
    val (_, _, ew, eh) = Draw.textExtents("hello")
    val w2 = Draw.width2("hello", 3)
    results = s"width $w, measure ${mw}x$mh, extents ${ew}x$eh, width2 $w2"
    println(results)
    assert(w > 0 && mw > 0 && mh > 0 && w2 > 0 && w2 < w, results)
    val win = Window(200, 60, "measured")
    win.end()
    win.show()
    App.run()
