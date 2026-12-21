package fltktest

import java.nio.charset.StandardCharsets.UTF_8

import fltk.*
import harness.Find

/** Checks [[Utf8]] from outside. The font chooser: every system font after
  * FLTK's 16, bold and italic marked, or each in its own face with "Self";
  * the sizes of the chosen font and the size picked; fixed or proportional,
  * against the widths measured here; Select printing the font and setting
  * the extra font; closing it hides both windows. The Unicode window: the
  * strings and their lower and upper case; the plane's 4,000 lines, around
  * the surrogates' gap; the escaping input; the drop box's description of a
  * character. The starting state is restored at the end.
  */
object Utf8Check extends harness.Example:
  def source = harness.Source.fltk("test/utf8.cxx")
  def run(): Unit = Find.keepingOutput(_root_.fltktest.Utf8.main(Array.empty))

  override def selfTest(): Unit =
    import _root_.fltktest.Utf8 as P
    val fonts = P.fontobj
    val sizes = P.sizeobj
    def pick(b: HoldBrowser, line: Int): Unit = { b.select(line); b.doCallback() }
    def listed(line: Int): (String, Boolean, Boolean) = Font(15 + line).fontNameAndStyle
    val extraFace = App.getFont(P.extraFont)

    // the font chooser: the fonts after FLTK's own 16
    val count = App.fontCount
    assert(P.fontCount == count && P.fntCnt.value == count && fonts.size == count - 16, s"${P.fontCount} $count ${fonts.size}")
    for line <- 1 to fonts.size do
      val (name, bold, italic) = listed(line)
      val expected = (if bold then "@b" else "") + (if italic then "@i" else "") + "@." + name
      assert(fonts.text(line).contains(expected.take(127)), s"line $line: ${fonts.text(line)}, expected $expected")
    assert(fonts.value == 1 && P.textobj.font == 16 && P.textobj.widget.label == P.label, "line 36")
    // its sizes: FLTK's list, a 0 first meaning any size
    def sizesShown(font: Int, picked: Int): Unit =
      val s = App.getFontSizes(Font(font))
      val shown = (1 to sizes.size).map(sizes.text(_).getOrElse(""))
      if s.isEmpty then assert(shown.isEmpty, "line 41")
      else if s(0) == 0 then
        val upTo = math.max(64, s.last - 1 + 1)
        assert(shown == (1 to upTo).map(i => if s.drop(1).contains(i) then s"@b$i" else s"$i"), shown.toString)
        assert(sizes.value == picked && P.textobj.size == picked, s"${sizes.value} ${P.textobj.size}")
      else assert(shown == s.map(i => s"@b$i"), shown.toString)
    sizesShown(16, 16)
    // the sample: 'Font Sample', printable ASCII ('@' doubled), then every 9th code point from U+00A1
    assert(P.label.startsWith("Font Sample\n!\"#$%&'()*+,-./0123456789:;<=>?\n@@AB") && P.label.contains("¡ª"), "line 49")

    // a size picked, kept for the next font
    pick(sizes, 20)
    assert(P.pickedsize == 20 && P.textobj.size == 20, "line 53")

    // fixed or proportional: the widths of 26 wide and 26 narrow letters
    def pitch(font: Int, size: Int): String =
      Draw.setFont(Font(font), size)
      val w1 = Draw.measure("MHMHWWMHMHMHM###WWX__--HUW", 0, drawSymbols = false)._1
      val w2 = Draw.measure("iiiiiiiiiiiiiiiiiiiiiiiiii", 0, drawSymbols = false)._1
      if w1 == w2 then "fixed" else if math.abs(w1 - w2) * 5.0 <= w1 then "near" else "prop"
    val fixedLine = (1 to fonts.size).find(l => listed(l)._1.matches("(?i).*(courier|menlo|monaco|mono).*"))
    val propLine  = (1 to fonts.size).find(l => listed(l)._1.matches("(?i).*(helvetica|arial|sans).*") && !listed(l)._1.matches("(?i).*mono.*"))
    var seen = Set.empty[String]
    for line <- (List(1, fonts.size) ++ fixedLine ++ propLine).distinct do
      pick(fonts, line)
      assert(P.textobj.font == 15 + line && P.textobj.size == P.pickedsize, "line 66")
      sizesShown(15 + line, 20)
      assert(P.fixProp.value == pitch(15 + line, P.textobj.size), s"${listed(line)._1}: ${P.fixProp.value}")
      seen += P.fixProp.value
    if fixedLine.isDefined && propLine.isDefined then assert(seen.contains("prop") && seen.exists(_ != "prop"), seen.toString)

    // "Self": each name in its own face; the list keeps its place
    // (Fl_Browser::topline() reports the line on top at the last draw)
    def top: Int = { fonts.redraw(); for _ <- 1 to 5 do App.waitFor(0.02); fonts.topLine }
    fonts.topLine = 5
    assert(top == 5, s"top line $top")
    P.ownFace.value = true
    P.ownFace.doCallback()
    assert(fonts.size == count - 16 && fonts.text(3).contains(s"@F18@.${listed(3)._1}".take(127)) && top == 5, s"${fonts.text(3)} ${listed(3)} top ${fonts.topLine}")
    P.ownFace.value = false
    P.ownFace.doCallback()
    assert(fonts.text(3).exists(_.endsWith("@." + listed(3)._1.take(120))), "line 82")

    // Select: prints the font and size, and makes it the extra font
    pick(fonts, 2)
    pick(sizes, 12)
    val before = Find.printed.size
    P.chooseBtn.doCallback()
    val out = Find.printed.drop(before)
    assert(out == List("idx 17", s"User name :${listed(2)._1}:", s"FLTK name :${App.getFont(Font(17))}:", "size 12", ""), out.toString)
    assert(App.getFont(P.extraFont) == App.getFont(Font(17)), "line 91")
    Font.set(P.extraFont, extraFace)

    // the Unicode window: the strings, lower and upper case as FLTK's tables
    assert(P.i1.value == "ABCabcàèéïßîöüã123😄👍.")
    assert(P.i2.value == "abcabcàèéïßîöüã123😄👍.", P.i2.value)
    assert(P.i3.value == "ABCABCÀÈÉÏßÎÖÜÃ123😄👍.", P.i3.value)
    assert(P.i4.value.getBytes(UTF_8).toSeq == "\\->e".getBytes(UTF_8).toSeq ++ Seq(0xcc, 0x82, '='.toInt, 0xc3, 0xaa).map(_.toByte), "line 98")
    assert(P.i5.value.codePoints().toArray.toSeq == Seq(1610, 1608, 1606, 1604, 1603, 1608, 1583) && P.i5.textSize == 30, "line 99")
    assert(P.i6.value == P.i5.value.mkString(" ") && P.i6.textFont == P.extraFont, "line 100")
    // the right-to-left inputs draw their text with fl_rtl_draw (which the SVG surface writes as is)
    for i <- List(P.i5, P.i6) do assert(Find.drawnTexts(i).contains(i.value), Find.drawnTexts(i).toString)
    assert(P.o9.value.getBytes(UTF_8).map(_ & 0xff).toSeq ==
      Seq(0xe4, 0xbd, 0x95, 0xe3, 0x82, 0x82, 0xe8, 0xa1, 0x8c, 0xe3, 0x82, 0x8b, 0xe3, 0x80, 0x82))
    assert(App.getFont(P.extraFont) == (if scala.scalanative.meta.LinktimeInfo.isMac then "Monaco" else "-*-*-*-*-*-*-*-*-*-*-*-*-iso10646-1"), "line 103")

    // the plane, 16 code points a line, without the surrogates
    val lines = P.thescroll.children.collect { case i: Input => i }.grouped(2).map(p => (p(0), p(1))).toVector
    assert(lines.size == (0xd80 - 2) + (0x1000 - 0xe00), lines.size.toString)
    val starts = ((2 until 0xd80) ++ (0xe00 until 0x1000)).map(_ * 16)
    for ((label, text), start) <- lines.zip(starts) do
      assert(label.value == f"0x$start%06X" && label.textFont == Font.Courier && text.textFont == P.extraFont, label.value)
      assert(text.value.codePoints().toArray.toSeq == (start until start + 16), label.value)
    val gap = P.thescroll.children.collect { case f: Frame => f }
    assert(gap.size == 1 && gap.head.label == "U+D800 … U+DFFF: UTF-16 surrogate pairs" && gap.head.color == Color.Yellow.lighter, "line 113")
    val (beforeGap, afterGap) = (lines(0xd80 - 3)._1, lines(0xd80 - 2)._1)
    assert(beforeGap.value == "0x00D7F0" && gap.head.y == beforeGap.y + 25 && afterGap.y == gap.head.y + 25, afterGap.value)

    // the escaping input: bytes outside printable ASCII in octal, '\' doubled
    assert(P.i8.value.isEmpty && P.i7.when == CallbackTrigger.Changed, "line 118")
    P.i7.value = "a\\b é"
    P.i7.doCallback()
    assert(P.i8.value == "a\\\\b \\303\\251", P.i8.value)
    P.i7.value = P.rToLTxt
    P.i7.doCallback()
    assert(P.i8.value == P.rToLTxt.getBytes(UTF_8).map(b => f"\\${(b >> 6) & 3}%o${(b >> 3) & 7}%o${b & 7}%o").mkString, P.i8.value)

    // the drop box: the character, its bytes and its code point
    assert(P.describe("é".getBytes(UTF_8)) == "é \\xc3\\xa9 0x0000e9")
    assert(P.describe("😄 and more".getBytes(UTF_8)) == "😄 \\xf0\\x9f\\x98\\x84 0x01f604")
    assert(P.describe("Ab".getBytes(UTF_8)) == "A \\x41 0x000041" && P.describe(Array.emptyByteArray) == "")
    assert(P.utf8decode(Array(0x80.toByte)) == (0x20ac, 1) && P.utf8decode(Array(0xc3.toByte)) == (0xc3, 1), "line 130")
    assert(P.utf8decode(Array(0xe0, 0x9f, 0x80).map(_.toByte)) == (0xe0, 1)) // overlong
    assert(P.db.handleEvent(Event.DndEnter) && P.db.handleEvent(Event.DndRelease), "line 132")
    assert(P.db.handleEvent(Event.Paste), "line 133")
    assert(P.db.value == P.describe(App.eventText.getBytes(UTF_8).take(App.eventLength)), P.db.value)

    // closing either window hides both
    P.fntChooserWin.doCallback()
    assert(!P.fntChooserWin.shown && !P.mainWin.shown, "line 138")

    // back to the start
    P.db.value = "unichar drop box"
    P.i7.value = P.rToLTxt
    P.i8.value = ""
    pick(fonts, 1)
    pick(sizes, 16)
    fonts.topLine = 1
    assert(P.textobj.font == 16 && P.textobj.size == 16 && App.getFont(P.extraFont) == extraFace, "line 147")
    P.mainWin.show()
    P.fntChooserWin.show()
