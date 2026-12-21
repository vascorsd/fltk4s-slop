package fltktest

import fltk.*
import harness.Find

/** Checks [[Fonts]] from outside: the browser lists every font FLTK knows
  * after `Fl::set_fonts`, bold and italic ones marked; the sizes browser
  * follows the font's sizes; the sample is drawn in the font and size picked
  * (read from an SVG drawing of it); and the vector font editor: points,
  * gaps and Back edit the letter, the arrows change it, the letter is drawn
  * as blue lines (read back from the window), and its C output, written to
  * a temp file (Save itself, with its file chooser, is never pressed).
  */
object FontsCheck extends harness.Example:
  def source = harness.Source.fltk("test/fonts.cxx")
  def run(): Unit = _root_.fltktest.Fonts.main(Array.empty)

  override def selfTest(): Unit =
    import _root_.fltktest.Fonts as P
    val Seq(fontobj, sizeobj) = Find.all[HoldBrowser].sortBy(_.x): @unchecked
    val sample = P.textobj.widget
    // the sample's texts as an SVG drawing writes them: (family, bold, size, text)
    def drawn(): List[(String, Boolean, Int, String)] =
      val f = java.io.File.createTempFile("fonts-check", ".svg")
      try
        scala.util.Using.resource(SvgFileSurface(sample.w, sample.h, f.getPath))(_.draw(sample))
        val svg = String(java.nio.file.Files.readAllBytes(f.toPath), "UTF-8")
        """<text [^>]*font-family="([^"]*)"( font-weight="bold")?[^>]* font-size="(\d+)"[^>]*>([^<]*)</text>""".r
          .findAllMatchIn(svg).map(m => (m.group(1), m.group(2) != null, m.group(3).toInt, m.group(4))).toList
      finally { val _ = f.delete() }
    def pickFont(line: Int): Unit = { fontobj.select(line); fontobj.doCallback() }
    def pickSize(line: Int): Unit = { sizeobj.select(line); sizeobj.doCallback() }
    def sizeLines(font: Int, picked: Int): List[String] =
      val s = App.getFontSizes(Font(font)).toList
      if s.isEmpty then Nil
      else if s.head == 0 then
        (1 until (64 max s.last)).map(i => if s.tail.contains(i) then s"@b$i" else s"$i").toList
      else s.map(i => s"@b$i")
    def lines(b: HoldBrowser) = (1 to b.size).map(b.text(_).getOrElse("")).toList

    // the fonts: all of FLTK's table; the first four are Helvetica, bold, italic, both
    assert(fontobj.size == App.fontCount && fontobj.size > 16, s"${fontobj.size} fonts, FLTK has ${App.fontCount}")
    val styles = (0 until 4).map(i => Font(i).fontNameAndStyle).map((_, b, i) => (b, i))
    assert(styles == Seq((false, false), (true, false), (false, true), (true, true)), styles.toString)
    for i <- 1 to fontobj.size do
      val (name, b, it) = Font(i - 1).fontNameAndStyle
      val mark          = (if b then "@b" else "") + (if it then "@i" else "")
      val text          = fontobj.text(i).getOrElse("")
      assert(text == (if mark.isEmpty then name else mark + "@." + name), s"font line $i: '$text'")

    // at the start: the first font, its sizes, 14 picked; the sample in it
    assert(fontobj.value == 1 && P.textobj.font == 0 && P.textobj.size == 14)
    assert(lines(sizeobj) == sizeLines(0, 14), s"sizes ${lines(sizeobj).take(5)}")
    val label = sample.label
    assert(label.startsWith("Hello, world!\n!\"#$%&") && label.contains("?\n@@AB") && label.contains("¡ª") &&
      label.contains("׹") && !label.exists(c => c >= '؀'), "the sample string")
    val start = drawn()
    assert(start.nonEmpty && start.forall((f, b, s, _) => f == "Helvetica" && !b && s == 14) &&
      start.head._4 == "Hello, world!", start.take(2).toString)

    // a size, then a font: the font keeps the size picked
    val big = lines(sizeobj).indexWhere(_.endsWith("30")) + 1
    assert(big > 0)
    pickSize(big)
    assert(P.pickedsize == 30 && P.textobj.size == 30 && drawn().forall(_._3 == 30), "size 30")
    pickFont(6) // font 5: Courier bold
    assert(P.textobj.font == 5 && lines(sizeobj) == sizeLines(5, 30) && P.pickedsize == 30, s"font 5: ${sizeobj.value}")
    if App.getFontSizes(Font(5)).headOption.contains(0) then assert(sizeobj.value == 30, s"size line ${sizeobj.value}")
    assert(drawn().forall((f, b, s, _) => f == "Courier" && b && s == 30), drawn().take(1).toString)

    // the editor (F1 opens it: cfltk can't set the key of an event, so it is made here)
    assert(P.vectorFontEditor == null)
    val ed = P.createEditor()
    P.vectorFontEditor = ed
    ed.show()
    try
      val letter = ed.child(0).get
      val dots   = Find.all[Button].filter(_.box == BoxType.OvalBox)
      def dot(i: Int, j: Int) = dots.find(b => b.x == i * 16 + 13 && b.y == j * 32 + 21).get
      def button(l: String)   = Find.labelled[Button](l)
      def cmds                = P.vec('A').takeWhile(_ != 0).map(_ & 0xff).toList
      // a patch between the points (0, 1) and (0, 2), away from the dots
      def between(): Option[Set[(Int, Int, Int)]] =
        ed.redraw(); App.flush()
        Draw.captureWindowPart(ed, 16, 72, 4, 4).map { img =>
          try img.toRgbData.grouped(3).map(p => (p(0) & 0xff, p(1) & 0xff, p(2) & 0xff)).toSet finally img.close()
        }
      assert(dots.size == 64 && letter.label == "A" && letter.labelSize == 200)
      // the window is drawn once the event loop has run; the screen is read back on macOS
      for _ <- 1 to 40 if between().isEmpty do App.waitFor(0.05)
      val before = between()
      assert(before.isDefined || !scala.scalanative.meta.LinktimeInfo.isMac, "the editor can't be read back")
      dot(0, 1).doCallback(); dot(0, 2).doCallback()
      button("Gap").doCallback(); dot(1, 1).doCallback()
      assert(cmds == List(1, 2, 64, 9), cmds.toString)
      button("Back").doCallback()
      assert(cmds == List(1, 2, 64), cmds.toString)
      for got <- between() do
        assert(got == Set(Color.Blue.toRgb) && !before.contains(got), s"between the points: $got, before $before")
      // the point (0, 0) is command 0, the end: it adds nothing (as in the original)
      dot(0, 0).doCallback()
      assert(cmds == List(1, 2, 64))

      // the arrows: the next and previous letters, each with its own commands
      button("->").doCallback()
      assert(letter.label == "B" && P.currentChar == 'B' && P.vec('B')(0) == 0)
      button("<-").doCallback()
      assert(letter.label == "A" && P.currentChar == 'A' && cmds == List(1, 2, 64))
      assert(button("->").shortcut == Shortcut.key(Key.Right) && button("Save").shortcut == (Shortcut.Command | 's'))

      // what Save writes, written to a temp file
      val f = java.io.File.createTempFile("fonts-check", ".c")
      try
        assert(P.writeFontData(f.getPath))
        val out = String(java.nio.file.Files.readAllBytes(f.toPath), "ISO-8859-1")
        assert(out.startsWith("\nstatic const char *font_data[128] = {\n  /*00*/0, /*01*/0, /*02*/0, /*03*/0, \n  /*04*/0, ") &&
          out.contains("/*@*/0, /*A*/\"\\01\\02\\100\", /*B*/0, /*C*/0, \n  ") && out.endsWith("/*7F*/0\n  };\n\n"), out)
      finally { val _ = f.delete() }

      button("Clear").doCallback()
      assert(cmds.isEmpty)
    finally ed.hide()

    // back to the start, for the screenshot
    pickSize(lines(sizeobj).indexWhere(_.endsWith("14")) + 1); pickFont(1)
    assert(P.textobj.font == 0 && P.pickedsize == 14 && lines(sizeobj) == sizeLines(0, 14))
