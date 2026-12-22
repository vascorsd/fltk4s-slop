package fltktest

import fltk.*
import harness.Find

/** Checks [[FltkVersions]] from outside: the platform title, three OK marks
  * for the versions of FLTK 1.4.5, and the grid's layout.
  */
object FltkVersionsCheck extends harness.Example:
  def source = harness.Source.fltk("test/fltk-versions.cxx")
  def run(): Unit = _root_.fltktest.FltkVersions.main(Array.empty)

  override def selfTest(): Unit =
    val grid = Find.all[Grid].head
    val title :: box = Find.all[Frame]: @unchecked
    assert(box.size == 9, s"${box.size} version boxes")
    // (macOS is the only platform supported)
    // (what the original shows on X11 needs fl_x11_display(), which cfltk lacks: see the port)
    val platform = if scala.scalanative.meta.LinktimeInfo.isMac then "macOS (native)"
      else "X11 or Wayland (backend unknown or display not opened)"
    assert(title.label == platform && title.labelSize == 20, s"title '${title.label}' ${title.labelSize}")
    assert(Seq(2, 5, 8).map(i => box(i).label) == Seq("OK", "OK", "OK"),
      s"version checks: ${box.map(_.label).mkString(" | ")}")
    assert(box(0).label == "FL_VERSION        = 1.0405" && box(3).label == "FL_API_VERSION    =  10405",
      s"'${box(0).label}', '${box(3).label}'")
    // the title spans the three columns, inside the 20 px margins
    grid.layout()
    // (rows are at least 40 and 30 high; the window's extra height is shared among them)
    assert(title.x == 20 && title.w == grid.w - 40 && title.h >= 40, s"title ${title.x},${title.w}x${title.h}")
    assert(box(0).x == 20 && box(1).x > box(0).x && box(2).x > box(1).x && box(0).h >= 30)
    assert(box(2).x + box(2).w == title.x + title.w, "the OK column ends at the title's right edge")
