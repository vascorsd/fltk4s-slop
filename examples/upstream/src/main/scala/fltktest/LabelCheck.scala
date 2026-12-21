package fltktest

import scala.util.Using

import fltk.*
import harness.Find

/** Checks [[Label]] from outside, reading where the window draws the box's
  * label from an SVG of it (FLTK writes each string as
  * `<text x y ... font-size ... textLength>`,
  * src/drivers/SVG/Fl_SVG_File_Surface.cxx:283-284, the baseline's start in
  * window coordinates): the toggles set the alignment flags and the label
  * moves with them (outside left or above the box, inside at an edge,
  * wrapped into lines that fit it); the image toggle adds and removes a
  * 32x32 image; the sliders set the font and size; the input sets the text;
  * the label type choice sets the type, and "symbol" puts `@->` in, drawn
  * as a symbol rather than text.
  */
object LabelCheck extends harness.Example:
  def source = harness.Source.fltk("test/label.cxx")
  def run(): Unit = _root_.fltktest.Label.main(Array.empty)

  final case class Drawn(x: Int, y: Int, size: Int, width: Int, text: String)

  private def drawn(w: Widget): List[Drawn] =
    val f = java.io.File.createTempFile("fltk-check", ".svg")
    val svg =
      try
        Using.resource(SvgFileSurface(w.w, w.h, f.getPath))(_.draw(w))
        String(java.nio.file.Files.readAllBytes(f.toPath), "UTF-8")
      finally { val _ = f.delete() }
    """<text x="(-?\d+)" y="(-?\d+)"[^>]*font-size="(\d+)"[^>]*textLength="(\d+)">([^<]*)</text>""".r
      .findAllMatchIn(svg)
      .map(m => Drawn(m.group(1).toInt, m.group(2).toInt, m.group(3).toInt, m.group(4).toInt,
        m.group(5).replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")))
      .toList

  override def selfTest(): Unit =
    val window = Find.window
    val input  = Find.labelled[Input]("Label:")
    val text   = Find.all[Frame].find(b => b.w == 200 && b.h == 100).getOrElse(throw AssertionError("no 200x100 box"))
    val (bx, by) = (text.x, text.y)
    def toggle(l: String) = Find.labelled[ToggleButton](l)
    def press(l: String)  = Find.press(toggle(l))
    val fox = "The quick brown fox jumped over the lazy dog."
    def label(): List[Drawn] = shown().filter(d => d.text.trim.length > 3 && text.label.contains(d.text.trim))
    // what the window draws, less the input's text (the input shows the label's text too)
    def shown(): List[Drawn] = drawn(window).filter(d => !(d.y > input.y && d.y <= input.y + input.h))

    assert(input.value == fox && text.label == fox, s"label is '${text.label}'")
    assert(text.box == BoxType.EngravedBox && text.align == Align.Center && text.labelType == LabelType.Normal, "box, align or type")

    // centered: one line, wider than the box, overflowing it on both sides equally
    val List(center) = label(): @unchecked
    assert(center.text == fox && center.size == 14 && center.width > 200 &&
      math.abs((center.x - bx) - (bx + 200 - (center.x + center.width))) <= 1, center.toString)

    // left: outside, ending before the box; top: above it
    press("left")
    assert(text.align == Align.Left, text.align.toString)
    val List(left) = label(): @unchecked
    assert(left.x + left.width <= bx && left.y > by && left.y < by + 100, left.toString)
    press("left"); press("top")
    assert(text.align == Align.Top, text.align.toString)
    val List(top) = label(): @unchecked
    assert(top.y < by && top.x == center.x, top.toString)
    press("top")

    // inside + wrap: lines that fit the box, starting at its left edge with left too
    press("inside"); press("wrap"); press("left")
    assert(text.align == (Align.Inside | Align.Wrap | Align.Left), text.align.toString)
    val lines = label()
    assert(lines.size >= 2 && lines.forall(d => d.x >= bx && d.x - bx <= 8 && d.x + d.width <= bx + 200) &&
      lines.map(_.y).distinct.size == lines.size, lines.toString)
    press("left"); press("wrap")
    // inside, right: one line ending at the box's right edge (it is wider than the box)
    press("right")
    val List(right) = label(): @unchecked
    assert(right.x + right.width <= bx + 200 && right.x + right.width >= bx + 190, right.toString)
    press("right"); press("inside")

    // the other flags go into align as they are
    for (l, a) <- Seq("bottom" -> Align.Bottom, "clip" -> Align.Clip, "T o I" -> Align.TextOverImage,
                      "I | T" -> Align.ImageNextToText, "back" -> Align.ImageBackdrop) do
      press(l)
      assert(text.align == a, s"$l: ${text.align}")
      press(l)
    assert(text.align == Align.Center)

    // the image toggle
    press("image")
    assert(text.image.exists(i => i.w == 32 && i.h == 32), s"image is ${text.image}")
    press("image")
    assert(text.image.isEmpty, "image toggle off leaves the image")

    // font and size
    val fonts = Find.labelled[HorValueSlider]("Font:")
    val sizes = Find.labelled[HorValueSlider]("Size:")
    assert(fonts.value == 0 && sizes.value == 14 && fonts.maximum == 15 && sizes.minimum == 1 && sizes.maximum == 64, "slider ranges")
    fonts.value = 1; fonts.doCallback()
    sizes.value = 20; sizes.doCallback()
    assert(text.labelFont == Font.HelveticaBold && text.labelSize == 20, s"${text.labelFont} ${text.labelSize}")
    val List(big) = label(): @unchecked
    assert(big.size == 20 && big.width > center.width, big.toString)
    fonts.value = 0; fonts.doCallback()
    sizes.value = 14; sizes.doCallback()

    // the input sets the text
    Find.enter(input, "Hi")
    assert(text.label == "Hi" && shown().exists(_.text == "Hi"), shown().toString)

    // label types
    val choice = Find.all[Choice].head
    assert(choice.size == 6 && // 5 items and the terminator
       choice.value == 0 && choice.text(0).contains("FL_NORMAL_LABEL"), s"choice: ${choice.size} ${choice.value} ${choice.text(0)}")
    for (item, t) <- Seq("FL_SHADOW_LABEL" -> LabelType.Shadow, "FL_ENGRAVED_LABEL" -> LabelType.Engraved,
                         "FL_EMBOSSED_LABEL" -> LabelType.Embossed, "FL_NORMAL_LABEL" -> LabelType.Normal) do
      Find.pickMenuItem(choice, item)
      assert(text.labelType == t, s"$item: ${text.labelType}")
    // shadow draws the text twice
    Find.pickMenuItem(choice, "FL_SHADOW_LABEL")
    assert(shown().count(_.text == "Hi") == 2, shown().toString)
    // symbol: normal, and "@->" when the text isn't a symbol already; drawn as an arrow, not text
    Find.pickMenuItem(choice, "FL_SYMBOL_LABEL")
    assert(text.labelType == LabelType.Normal && input.value == "@->" && text.label == "@->", s"'${input.value}'")
    assert(drawn(window).exists(_.text == "@->") && !shown().exists(_.text.contains("->")), s"the symbol is drawn as text: ${drawn(window).filter(_.text.contains("-"))}")
    Find.enter(input, "@circle")
    Find.pickMenuItem(choice, "FL_SYMBOL_LABEL")
    assert(input.value == "@circle" && text.label == "@circle", "a symbol is replaced")

    // the margin sliders exist (they do nothing: not in cfltk)
    for l <- Seq("Hor:", "Vert:", "Image:") do { val _ = Find.labelled[HorValueSlider](l) }
    Find.enter(input, fox)
    Find.pickMenuItem(choice, "FL_NORMAL_LABEL")
