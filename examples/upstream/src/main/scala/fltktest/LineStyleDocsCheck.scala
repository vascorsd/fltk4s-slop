package fltktest

import scala.util.Using

import fltk.*
import harness.Find

/** Checks [[LineStyleDocs]] from outside: twelve boxes in a 6 x 2 grid, each
  * drawing its style's name and four two-segment lines, thin then thick, with its
  * style. The styles are read from the SVG FLTK writes for each box
  * (src/drivers/SVG/Fl_SVG_File_Surface.cxx writes each line's
  * `stroke-linecap` and `stroke-linejoin` in a `<path>`). The thick width grows with the
  * window.
  */
object LineStyleDocsCheck extends harness.Example:
  def source = harness.Source.fltk("test/line_style_docs.cxx")
  def run(): Unit = _root_.fltktest.LineStyleDocs.main(Array.empty)

  /** The SVG FLTK writes when drawing `w`. */
  private def svg(w: Widget): String =
    val f = java.io.File.createTempFile("fltk-check", ".svg")
    try
      Using.resource(SvgFileSurface(w.w, w.h, f.getPath))(_.draw(w))
      String(java.nio.file.Files.readAllBytes(f.toPath), "UTF-8")
    finally { val _ = f.delete() }

  /** (width, cap, join) of each two-segment line (a `<path>`) in `svg`. */
  private def strokes(svg: String): List[(Int, String, String)] =
    """<path[^>]*stroke-width:(\d+);stroke-linecap:(\w+);stroke-linejoin:(\w+)""".r
      .findAllMatchIn(svg).map(m => (m.group(1).toInt, m.group(2), m.group(3))).toList

  override def selfTest(): Unit =
    val grid  = Find.all[Grid].head
    val boxes = grid.children.toList
    assert(boxes.size == 12 && boxes.map(b => (b.w, b.h)).distinct.size <= 2, s"${boxes.size} boxes")
    val names = boxes.map(b => Find.drawnTexts(b))
    assert(names == List("FL_SOLID", "FL_DASH", "FL_DOT", "FL_DASHDOT", "FL_DASHDOTDOT", "",
      "FL_CAP_FLAT", "FL_CAP_ROUND", "FL_CAP_SQUARE", "FL_JOIN_MITER", "FL_JOIN_ROUND", "FL_JOIN_BEVEL")
      .map(n => if n.isEmpty then Nil else List(n)), s"names: $names")
    val thick = _root_.fltktest.LineStyleDocs.width(1)
    // (cap, join) each box asks for; FLTK's defaults are butt and miter.
    val styles = List(6 -> ("butt", "miter"), 7 -> ("round", "miter"), 8 -> ("square", "miter"),
      9 -> ("butt", "miter"), 10 -> ("butt", "round"), 11 -> ("butt", "bevel"))
    for (i, (cap, join)) <- styles do
      val lines = strokes(svg(boxes(i)))
      assert(lines == List((1, cap, join), (1, cap, join), (thick, cap, join), (thick, cap, join)),
        s"${names(i)}: $lines, wanted $cap / $join, widths 1 and $thick")
    assert(strokes(svg(boxes(5))).isEmpty, "the empty box drew lines")
    // A big window: the thick lines are 9 wide.
    val win = Find.window
    ResizeRule.resizeWindow(win, 1400, 900)
    svg(boxes(7))
    assert(_root_.fltktest.LineStyleDocs.width(1) == 9, s"thick width ${_root_.fltktest.LineStyleDocs.width(1)} in a big window")
    ResizeRule.resizeWindow(win, 740, 400)
