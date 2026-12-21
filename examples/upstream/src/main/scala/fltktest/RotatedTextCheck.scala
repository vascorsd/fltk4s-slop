package fltktest

import scala.util.Using

import fltk.*
import harness.Find

/** Checks [[RotatedText]] from outside, reading where the box draws its
  * rotated texts from an SVG of it (FLTK writes each as
  * `<g transform="translate(x,y) rotate(-angle)">` around the text,
  * src/drivers/SVG/Fl_SVG_File_Surface.cxx:299-303, in window
  * coordinates, made relative to the box here): centered, right- or
  * left-aligned, at 0 and 90 degrees; one copy for a normal label, 2 for
  * shadow, 7 for engraved; the input sets the text.
  */
object RotatedTextCheck extends harness.Example:
  def source = harness.Source.fltk("test/rotated_text.cxx")
  def run(): Unit = _root_.fltktest.RotatedText.main(Array.empty)

  final case class Drawn(x: Int, y: Int, angle: Int, text: String)

  private def drawn(w: Widget): List[Drawn] =
    val f = java.io.File.createTempFile("fltk-check", ".svg")
    val svg =
      try
        Using.resource(SvgFileSurface(w.w, w.h, f.getPath))(_.draw(w))
        String(java.nio.file.Files.readAllBytes(f.toPath), "UTF-8")
      finally { val _ = f.delete() }
    """<g transform="translate\((-?\d+),(-?\d+)\) rotate\((-?\d+)\)">\s*<text[^>]*>([^<]*)</text>""".r
      .findAllMatchIn(svg).map(m => Drawn(m.group(1).toInt - w.x, m.group(2).toInt - w.y, -m.group(3).toInt, m.group(4))).toList

  override def selfTest(): Unit =
    import _root_.fltktest.RotatedText as P
    val box = P.text.box
    assert(box.w == 200 && box.h == 100)
    def press(b: ToggleButton) = Find.press(b)

    // centered at 0 degrees: one text, its middle at the box's centre
    val List(center) = drawn(box): @unchecked
    assert(center.text == "Rotate Me!!!" && center.angle == 0 && center.y == 50, center.toString)
    // right-aligned: it ends at the centre, so it starts a whole width left
    press(P.rightb)
    val List(right) = drawn(box): @unchecked
    val width = 100 - right.x
    assert(width > 40 && right.y == 50 && math.abs(center.x - (100 - width / 2)) <= 1, s"$center, $right")
    press(P.rightb)
    // left-aligned: it starts at the centre
    press(P.leftb)
    assert(drawn(box) == List(Drawn(100, 50, 0, "Rotate Me!!!")), drawn(box).toString)
    press(P.leftb)

    // 90 degrees, centered: upwards, its middle at the centre
    P.angles.value = 90; P.angles.doCallback()
    val List(up) = drawn(box): @unchecked
    assert(up.angle == 90 && up.x == 100 && math.abs(up.y - (50 + width / 2)) <= 1, up.toString)
    P.angles.value = 0; P.angles.doCallback()

    // the label types: copies of the text, the last at the position
    val choice = Find.all[Choice].head
    Find.pickMenuItem(choice, "FL_SHADOW_LABEL")
    val shadow = drawn(box)
    assert(box.labelType == LabelType.Shadow && shadow.size == 2 &&
      shadow.head == center.copy(x = center.x + 2, y = center.y + 2) && shadow(1) == center, shadow.toString)
    Find.pickMenuItem(choice, "FL_ENGRAVED_LABEL")
    val engraved = drawn(box)
    assert(engraved.size == 7 && engraved.last == center && engraved.head == center.copy(x = center.x + 1), engraved.toString)
    Find.pickMenuItem(choice, "FL_NORMAL_LABEL")
    assert(drawn(box) == List(center))

    // the input sets the text; clip adds the clip flag
    Find.enter(P.input, "Hi")
    assert(drawn(box).map(_.text) == List("Hi"))
    press(P.clipb)
    assert(P.text.rtAlign.code == Align.Clip.code)
    press(P.clipb)
    Find.enter(P.input, "Rotate Me!!!")
