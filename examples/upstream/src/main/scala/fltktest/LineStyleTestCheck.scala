package fltktest

import scala.util.Using

import fltk.*

/** Checks [[LineStyleTest]] from outside: what the test window draws, read
  * from the SVG FLTK writes for it (src/drivers/SVG/Fl_SVG_File_Surface.cxx:
  * each rectangle and line with its colour, width, dashes, cap and join).
  * The choices and sliders set the style; "Line" draws everything again
  * in thin black; "Move" moves it; the dash lengths end at the first 0.
  */
object LineStyleTestCheck extends harness.Example:
  def source = harness.Source.fltk("test/line_style.cxx")
  def run(): Unit = _root_.fltktest.LineStyleTest.main(Array.empty)

  private def svg(w: Widget): String =
    val f = java.io.File.createTempFile("fltk-check", ".svg")
    try
      Using.resource(SvgFileSurface(w.w, w.h, f.getPath))(_.draw(w))
      String(java.nio.file.Files.readAllBytes(f.toPath), "UTF-8")
    finally { val _ = f.delete() }

  final case class Stroke(kind: String, x: String, color: String, width: Int, dashes: String, cap: String, join: String)

  /** The rectangles and lines drawn with a stroke, in order. */
  private def strokes(w: Widget): List[Stroke] =
    ("""<(rect|path) (?:x="([^"]*)"|d="M ([^ ]*))[^>]*stroke="rgb\(([^)]*)\)" stroke-width="(\d+)" """ +
      """stroke-dasharray="([^"]*)" stroke-linecap="(\w+)" stroke-linejoin="(\w+)"""").r
      .findAllMatchIn(svg(w)).map { m =>
        Stroke(m.group(1), Option(m.group(2)).getOrElse(m.group(3)), m.group(4), m.group(5).toInt, m.group(6), m.group(7), m.group(8))
      }.toList

  override def selfTest(): Unit =
    import _root_.fltktest.LineStyleTest.*
    val red = "255,100,100"
    val start = strokes(test)
    assert(start == List(Stroke("rect", "10", red, 1, "none", "butt", "miter"), Stroke("path", "35.000000", red, 1, "none", "butt", "miter")),
      s"at the start: $start")
    // Cap, join, width and dashes; then the extra black line.
    choice(1).value = 2 // FL_CAP_ROUND
    choice(2).value = 3 // FL_JOIN_BEVEL
    sliders(3).value = 5
    sliders(5).value = 6; sliders(6).value = 3
    drawLine.value = true
    val styled = strokes(test)
    val thin   = List(Stroke("rect", "10", "0,0,0", 1, "none", "butt", "miter"), Stroke("path", "35.000000", "0,0,0", 1, "none", "butt", "miter"))
    assert(styled == List(Stroke("rect", "10", red, 5, "6.000,3.000", "round", "bevel"),
      Stroke("path", "35.000000", red, 5, "6.000,3.000", "round", "bevel")) ++ thin, s"styled: $styled")
    // Three lengths: FLTK would take all three; pairs only here. A 0 ends them.
    sliders(7).value = 4
    assert(strokes(test).head.dashes == "6.000,3.000", s"odd dashes: ${strokes(test).head}")
    sliders(6).value = 0
    assert(strokes(test).head.dashes == "none", s"dashes after a 0: ${strokes(test).head}")
    // Move: both drawings shift.
    sliders(4).value = 0
    assert(strokes(test).map(_.x) == List("0", "25.000000", "0", "25.000000"), s"moved: ${strokes(test)}")
    // For the screenshot: round, a wider line, back in place.
    sliders(4).value = 10
    choice(2).value = 2 // FL_JOIN_ROUND
    sliders(3).value = 8
    sliders(5).value = 0
    test.redraw()
