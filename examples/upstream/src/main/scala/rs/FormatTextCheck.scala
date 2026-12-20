package rs

import fltk.*
import harness.Find

/** Checks [[FormatText]] from outside, on the editor's style buffer and on
  * how it draws the text: typed text takes the current style; the controls
  * restyle the selection (the Font choice's Times included) and follow the
  * cursor; unused styles are dropped; "X" without a selection makes all the
  * text plain.
  */
object FormatTextCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/format_text.rs")
  def run(): Unit = _root_.rs.FormatText.main(Array.empty)

  /** A run of text drawn in one style: its font family as FLTK's SVG
    * surface names it (Courier, Helvetica or Times), size and colour.
    */
  private final case class Run(text: String, family: String, size: Int, rgb: (Int, Int, Int))

  private val TextElem = """<text [^>]*font-family="(\w+)"[^>]* font-size="(\d+)"[^>]* fill="rgb\((\d+),(\d+),(\d+)\)"[^>]*>([^<]*)</text>""".r
  // a horizontal line at least 2 px thick: an underline or strike-through
  // (Fl_Text_Display::draw_string draws them fsize/7 px thick)
  private val ThickLine = """<line x1="\d+" y1="(\d+)" x2="\d+" y2="(\d+)" style="stroke:rgb\([^)]*\);stroke-width:(\d+);""".r

  /** The editor drawn into an SVG file: its runs of text (adjacent runs in
    * the same style merged) and how many underlines or strike-throughs. The
    * selection is cleared while drawing (selected text gets contrasting
    * colours), then restored.
    */
  private def drawn(ed: TextEditor): (List[Run], Int) =
    val buf = ed.buffer.get
    val sel = buf.selectionPosition
    buf.unselect()
    val f = java.io.File.createTempFile("fltk-check", ".svg")
    try
      scala.util.Using.resource(SvgFileSurface(ed.w, ed.h, f.getPath))(_.draw(ed))
      val svg  = String(java.nio.file.Files.readAllBytes(f.toPath), "UTF-8")
      val runs = TextElem.findAllMatchIn(svg).toList.map { m =>
        Run(m.group(6).replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&"),
          m.group(1), m.group(2).toInt, (m.group(3).toInt, m.group(4).toInt, m.group(5).toInt))
      }.filter(_.text.nonEmpty)
      val merged = runs.foldLeft(List.empty[Run]) {
        case (last :: rest, r) if last.copy(text = "") == r.copy(text = "") => last.copy(text = last.text + r.text) :: rest
        case (acc, r)                                                     => r :: acc
      }.reverse
      val lines = ThickLine.findAllMatchIn(svg).count(m => m.group(1) == m.group(2) && m.group(3).toInt >= 2)
      (merged, lines)
    finally
      val _ = f.delete()
      sel.foreach((s, e) => buf.select(s, e))

  private val Black = (0, 0, 0)
  private val Red   = (255, 0, 0)

  override def selfTest(): Unit =
    val ed                        = Find.all[TextEditor].head
    val List(font, choice, color) = Find.all[Choice]: @unchecked
    val buf                       = ed.buffer.get
    def styles                    = ed.styleBuffer.map(_.text)
    // typing: the modify callback styles the new text with the current style
    buf.insert(0, "abc")
    assert(styles.contains("AAA"), s"styles $styles")
    assert(drawn(ed) == (List(Run("abc", "Courier", 18, Black)), 0), s"drawn ${drawn(ed)}")
    // red for the selected first char: a second style
    buf.select(0, 1)
    color.value = 1
    color.doCallback()
    assert(styles.contains("BAA"), s"styles $styles")
    assert(drawn(ed)._1 == List(Run("a", "Courier", 18, Red), Run("bc", "Courier", 18, Black)), s"drawn ${drawn(ed)}")
    // Times for it: the label maps to Font.Times
    font.value = 2
    font.doCallback() // -> color's callback
    assert(drawn(ed)._1.headOption.contains(Run("a", "Times", 18, Red)), s"drawn ${drawn(ed)}")
    // the controls follow the cursor: a key released on the first char shows its style
    font.value = 0
    color.value = 0
    val at = ed.insertPosition
    ed.insertPosition = 0
    ed.handleEvent(Event.KeyUp)
    assert(font.value == 2 && color.value == 1, s"font ${font.value}, color ${color.value}")
    ed.insertPosition = at
    font.value = 0
    color.value = 0
    // underline the rest
    buf.select(1, 3)
    choice.value = 1
    choice.doCallback() // -> color's callback
    // "BCC", renumbered: the old style A is gone, the table stays compact;
    // the underlined style draws a line
    assert(styles.contains("ABB"), s"styles $styles")
    val (runs, lines) = drawn(ed)
    assert(runs == List(Run("a", "Times", 18, Red), Run("bc", "Courier", 18, Black)) && lines >= 1, s"drawn ${drawn(ed)}")
    // "X" without a selection: one plain style for everything
    buf.unselect()
    Find.labelled[Button]("X").doCallback()
    assert(styles.contains("AAA"), s"styles $styles")
    assert(drawn(ed) == (List(Run("abc", "Courier", 16, Black)), 0), s"drawn ${drawn(ed)}")
