// Ported from FLTK `test/utf8.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/utf8.cxx
//   Copyright 1998-2026 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import java.nio.charset.StandardCharsets.UTF_8

import scala.scalanative.meta.LinktimeInfo

import fltk.*

/** The UTF-8 test: a font chooser for the system's fonts, and a window with
  * the Basic Multilingual Plane, 16 characters a line, beside inputs showing
  * a mixed Latin and emoji string, its lower and upper case, right-to-left
  * Arabic, an input that escapes what is typed into it, a box describing a
  * character dropped onto it, and Japanese.
  *
  * Differences: the original reads a starting code point from the command
  * line; this port doesn't read it (CLAUDE.md, "Safety"). cfltk has no
  * `fl_utf_tolower`, `fl_utf_toupper`, `fl_utf8decode` nor `fl_utf8fromwc`
  * (FINDINGS §9): the case is changed with Java's per-character mapping,
  * which gives FLTK's result for this string (FLTK's tables,
  * `src/xutf8/headers/case.h`), and `fl_utf8decode` is written out here. The
  * font list starts after FLTK's own 16 fonts, as in the original, but
  * picking nothing (line 0) is ignored: the original then reads before its
  * size table. All fonts are asked for with "*": FLTK's Xft and Cairo
  * drivers ignore the pattern the original passes on X11.
  */
object Utf8:
  val DefSize = 16 // default value for the font size picker

  var fntChooserWin: DoubleWindow = null
  var fontobj: HoldBrowser        = null
  var sizeobj: HoldBrowser        = null

  var fntCnt: ValueOutput     = null
  var refreshBtn: Button      = null
  var chooseBtn: Button       = null
  var fixProp: Output         = null
  var ownFace: CheckButton    = null

  var sizes: Array[IndexedSeq[Int]] = Array.empty
  var pickedsize                    = DefSize
  var label                         = ""

  var mainWin: DoubleWindow = null
  var thescroll: Scroll     = null
  var extraFont: Font       = Font.TimesBoldItalic

  var fontCount = 0
  var firstFree = 0

  def cbExit(): Unit =
    if fntChooserWin != null then fntChooserWin.hide()
    if mainWin != null then mainWin.hide()

  /** Class for displaying sample fonts. */
  final class FontDisplay(b: BoxType, x: Int, y: Int, w: Int, h: Int, l: String) extends WidgetWrapper[CustomWidget]:
    val widget: CustomWidget = CustomWidget(x, y, w, h, l)
    var font = 0
    var size = DefSize
    widget.box = b
    // Draw the sample text.
    widget.draw({ d =>
      Draw.drawBox(d.box, d.x, d.y, d.w, d.h, d.color) // draw_box()
      Draw.setFont(Font(font), size)
      Draw.setDrawColor(Color.Black)
      Draw.drawTextBox(d.label, d.x + 3, d.y + 3, d.w - 6, d.h - 6, d.align)
    }, superDraw = false)

    def testFixedPitch(): Int =
      Draw.setFont(Font(font), size)
      val (w1, _) = Draw.measure("MHMHWWMHMHMHM###WWX__--HUW", 0, drawSymbols = false)
      val (w2, _) = Draw.measure("iiiiiiiiiiiiiiiiiiiiiiiiii", 0, drawSymbols = false)
      if w1 == w2 then return 1 // exact match - fixed pitch
      // Is the font "nearly" fixed pitch? If it is within 5%, say it is...
      val f1    = w1.toDouble
      val f2    = w2.toDouble
      val delta = math.abs(f1 - f2) * 5.0
      if delta <= f1 then return 2 // nearly fixed pitch...
      0 // NOT fixed pitch

  var textobj: FontDisplay = null

  /** `atoi` of the text from its first digit on. */
  private def sizeOf(text: String): Int =
    text.dropWhile(c => c < '0' || c > '9').takeWhile(_.isDigit).take(9).toIntOption.getOrElse(0)

  def sizeCb(): Unit =
    val sizeIdx = sizeobj.value
    if sizeIdx == 0 then return
    pickedsize = sizeOf(sizeobj.text(sizeIdx).getOrElse("")) // convert the number string to a value
    // Now set the font view to the selected size and redraw it.
    textobj.size = pickedsize
    textobj.widget.redraw()

  def fontCb(): Unit =
    if fontobj.value == 0 then return // see the note above
    var fontIdx = fontobj.value + firstFree
    fontIdx -= 1

    textobj.font = fontIdx
    sizeobj.clear()

    val sizeArray = sizes(fontIdx - firstFree)
    val sizeCount = sizeArray.size
    if sizeCount == 0 then
      () // no preferred sizes - probably TT fonts etc...
    else if sizeArray(0) == 0 then
      // many sizes, probably a scaleable font with preferred sizes
      var j = 1
      var i = 1
      while i <= 64 || i < sizeArray(sizeCount - 1) do
        if j < sizeCount && i == sizeArray(j) then { sizeobj.add(s"@b$i"); j += 1 }
        else sizeobj.add(s"$i")
        i += 1
      sizeobj.select(pickedsize)
    else
      // some sizes, probably a font with a few fixed sizes available
      var w = 0
      for i <- 0 until sizeCount do
        // find the nearest available size to the current picked size
        if sizeArray(i) <= pickedsize then w = i
        sizeobj.add(s"@b${sizeArray(i)}")
      sizeobj.select(w + 1)
    sizeCb() // force selection of nearest valid size, then redraw

    // Now check to see if the font looks like a fixed pitch font or not...
    val looksFixed = textobj.testFixedPitch()
    if looksFixed != 0 then fixProp.value = if looksFixed > 1 then "near" else "fixed"
    else fixProp.value = "prop"

  def chooseCb(): Unit =
    var fontIdx = fontobj.value + firstFree
    if fontIdx == 0 then println("No font chosen")
    else
      fontIdx -= 1
      val (name, _, _) = Font(fontIdx).fontNameAndStyle
      print(s"idx $fontIdx\nUser name :$name:\n")
      print(s"FLTK name :${App.getFont(Font(fontIdx))}:\n")
      Font.set(extraFont, App.getFont(Font(fontIdx))) // Fl::set_font(extra_font, (Fl_Font)font_idx)

    val sizeIdx = sizeobj.value
    if sizeIdx == 0 then println("No size selected")
    else print(s"size ${sizeOf(sizeobj.text(sizeIdx).getOrElse(""))}\n\n")

    Console.flush()
    mainWin.redraw()

  def refreshCb(): Unit = mainWin.redraw()

  private var iWas = -1 // used to keep track of where we were in the list...
  def ownFaceCb(): Unit =
    var cursorRestore = false
    if iWas < 0 then iWas = 1 // not been here before
    else
      iWas = fontobj.topLine // record which was the topmost visible line
      fontobj.clear()
      // Populating the font widget can be slower than an old dog with three legs
      // on a bad day, show a wait cursor
      fntChooserWin.setCursor(Cursor.Wait)
      cursorRestore = true

    // Populate the font list with the names of the fonts found
    for fontIdx <- firstFree until fontCount do
      val (name, bold, italic) = Font(fontIdx).fontNameAndStyle
      val buffer =
        if !ownFace.value then
          // if the font is BOLD, set the bold attribute in the list, ditto for italic
          // Suppress subsequent formatting - some MS fonts have '@' in their name
          (if bold then "@b" else "") + (if italic then "@i" else "") + "@." + name
        else
          // Show font in its own face
          // this is neat, but really slow on some systems:
          // uses each font to display its own name
          s"@F$fontIdx@.$name"
      fontobj.add(buffer.take(127)) // char buffer[128]
    // now put the browser position back the way it was... more or less
    fontobj.topLine = iWas
    // restore the cursor
    if cursorRestore then fntChooserWin.setCursor(Cursor.Default)

  def createFontWidget(): Unit =
    // Create the font sample label
    val sb = StringBuilder("Font Sample\n")
    for c <- ' ' + 1 until 127 do
      if (c & 0x1f) == 0 then sb += '\n'
      if c == '@' then sb += '@'
      sb += c.toChar
    sb += '\n'
    var n = 0
    var c = 0xa1
    while c < 0x600 do
      n += 1
      if (n & 0x1f) == 0 then sb += '\n'
      sb.appendAll(Character.toChars(c)) // fl_utf8encode
      c += 9
    label = sb.toString

    // Create the window layout
    fntChooserWin = DoubleWindow(380, 420, "Font Selector")
    val tile = Tile(0, 0, 380, 420)
    val textgroup = Group(0, 0, 380, 105, "")
    textobj = FontDisplay(BoxType.EngravedBox, 10, 10, 360, 90, label) // FL_FRAME_BOX
    textobj.widget.align = Align.Top | Align.Left | Align.Inside | Align.Clip
    textobj.widget.color = Color(53)
    textobj.widget.selectionColor = Color(3)
    textgroup.box = BoxType.FlatBox
    textgroup.resizable(textobj.widget)
    textgroup.end()

    val fontgroup = Group(0, 105, 380, 315, "")
    fontobj = HoldBrowser(10, 110, 290, 270, "")
    fontobj.box = BoxType.EngravedBox // FL_FRAME_BOX
    fontobj.color = Color(53)
    fontobj.selectionColor = Color(3)
    fontobj.setCallback(_ => fontCb())
    fntChooserWin.resizable(fontobj)

    sizeobj = HoldBrowser(310, 110, 60, 270, "")
    sizeobj.box = BoxType.EngravedBox
    sizeobj.color = Color(53)
    sizeobj.selectionColor = Color(3)
    sizeobj.setCallback(_ => sizeCb())

    // Create the status bar
    val statBar = Group(10, 385, 380, 30, "")
    fntCnt = ValueOutput(10, 390, 40, 20, "")
    fntCnt.label = "fonts"
    fntCnt.align = Align.Right

    fixProp = Output(100, 390, 40, 20, "")
    fixProp.color = Color.Background
    fixProp.value = "prop"
    fixProp.visibleFocus = false

    ownFace = CheckButton(150, 390, 40, 20, "Self")
    ownFace.value = false
    ownFace.typeCode = 1 // FL_TOGGLE_BUTTON
    ownFace.visibleFocus = false
    ownFace.setCallback(_ => ownFaceCb())
    ownFace.tooltip = "Display font names in their own face"

    val dummy = Frame(220, 390, 1, 1, "")

    chooseBtn = Button(240, 385, 60, 30, "")
    chooseBtn.label = "Select"
    chooseBtn.setCallback(_ => chooseCb())

    refreshBtn = Button(310, 385, 60, 30, "")
    refreshBtn.label = "Refresh"
    refreshBtn.setCallback(_ => refreshCb())

    statBar.resizable(dummy)
    statBar.end()

    fontgroup.box = BoxType.FlatBox
    fontgroup.resizable(fontobj)
    fontgroup.end()
    tile.end()
    fntChooserWin.resizable(tile)
    fntChooserWin.end()
    fntChooserWin.setCallback(_ => cbExit())

  def makeFontChooser(): Int =
    // create the widget frame
    createFontWidget()

    // Load the system's available fonts: ask for everything
    fontCount = App.setFonts("*")

    // Populate the font list with the names of the fonts found
    firstFree = 16 // FL_FREE_FONT
    // Find out how many sizes are supported for each font face
    sizes = Array.tabulate(math.max(fontCount - firstFree, 0))(i => App.getFontSizes(Font(firstFree + i)))

    // Call this once to get the font browser loaded up
    ownFaceCb()

    fontobj.select(1)
    fontCb()

    fntCnt.value = fontCount
    fontCount

  /* End of Font Chooser Widget code */

  /* Unicode Font display widget */

  def boxCb(o: Button): Unit =
    thescroll.box = if o.value then BoxType.DownFrame else BoxType.NoBox
    thescroll.redraw()

  /** `right_left_input`: an input drawing its text right to left. */
  def rightLeftInput(x: Int, y: Int, w: Int, h: Int): Input =
    val in = Input(x, y, w, h, "")
    in.draw({ i =>
      if i.typeCode != 3 then // FL_HIDDEN_INPUT
        val b = i.box
        if i.damage.has(Damage.All) then Draw.drawBox(b, i.x, i.y, i.w, i.h, i.color)
        // drawtext
        val (xx, yy, ww) = (i.x + b.dx + 3, i.y + b.dy, i.w - b.dw - 6)
        Draw.setDrawColor(i.textColor)
        Draw.setFont(i.textFont, i.textSize)
        Draw.drawRtl(i.value, xx + ww, yy + Draw.height - Draw.descent)
    }, superDraw = false)
    in

  /** What `i7_cb` writes in `i8`: the bytes of `s`, those outside printable
    * ASCII as octal escapes, and backslashes doubled.
    */
  def escape(s: String): String =
    val nb  = "01234567"
    val buf = StringBuilder()
    for p <- s.getBytes(UTF_8) do
      if p < ' ' || p > 126 then
        buf += '\\'
        buf += nb((p >> 6) & 0x3)
        buf += nb((p >> 3) & 0x7)
        buf += nb(p & 0x7)
      else
        if p == '\\' then buf += '\\'
        buf += p.toChar
    buf.toString

  def i7Cb(i7: Input, i8: Input): Unit = i8.value = escape(i7.value)

  /** `fl_utf8decode` (src/fl_utf8.cxx): the first character of `t` and its
    * length; invalid bytes are one character each, as CP1252 or ISO-8859-1.
    */
  def utf8decode(t: Array[Byte]): (Int, Int) =
    def at(i: Int)   = if i < t.length then t(i) & 0xff else 0
    def cont(i: Int) = i < t.length && (at(i) & 0xc0) == 0x80
    val cp1252 = Array(0x20ac, 0x0081, 0x201a, 0x0192, 0x201e, 0x2026, 0x2020, 0x2021,
      0x02c6, 0x2030, 0x0160, 0x2039, 0x0152, 0x008d, 0x017d, 0x008f,
      0x0090, 0x2018, 0x2019, 0x201c, 0x201d, 0x2022, 0x2013, 0x2014,
      0x02dc, 0x2122, 0x0161, 0x203a, 0x0153, 0x009d, 0x017e, 0x0178)
    val c = at(0)
    def three = if !cont(2) then (c, 1) else (((c & 0x0f) << 12) + ((at(1) & 0x3f) << 6) + (at(2) & 0x3f), 3)
    def four =
      if !cont(2) || !cont(3) then (c, 1)
      else (((c & 0x07) << 18) + ((at(1) & 0x3f) << 12) + ((at(2) & 0x3f) << 6) + (at(3) & 0x3f), 4)
    if c < 0x80 then (c, 1)
    else if c < 0xa0 then (cp1252(c - 0x80), 1)
    else if c < 0xc2 || !cont(1) then (c, 1)
    else if c < 0xe0 then (((c & 0x1f) << 6) + (at(1) & 0x3f), 2)
    else if c == 0xe0 then (if at(1) < 0xa0 then (c, 1) else three)
    else if c < 0xf0 then three
    else if c == 0xf0 then (if at(1) < 0x90 then (c, 1) else four)
    else if c < 0xf4 then four
    else if c == 0xf4 then (if at(1) > 0x8f then (c, 1) else four)
    else (c, 1)

  /** What the drop box shows for dropped text `t`: its first character, its
    * bytes in hex, and its code point.
    */
  def describe(t: Array[Byte]): String =
    val lut       = "0123456789abcdef"
    val (ucode, n) = utf8decode(t)
    if n == 0 then return ""
    val d = StringBuilder()
    val first = t.take(n)
    if first.isEmpty || first.contains(0.toByte) then return "" // a C string ends at its 0
    d ++= String(first, UTF_8)
    d += ' '
    for b <- first do
      d ++= "\\x"; d += lut((b >> 4) & 0x0f); d += lut(b & 0x0f)
    d ++= " 0x"
    for shift <- List(20, 16, 12, 8, 4, 0) do d += lut((ucode >> shift) & 0x0f)
    d.toString

  /** `UCharDropBox`: an output that takes dropped text. */
  def ucharDropBox(x: Int, y: Int, w: Int, h: Int, label: String): Output =
    val o = Output(x, y, w, h, label)
    o.superHandleFirst(false)
    o.handle { (o, event) =>
      if event == Event.DndEnter || event == Event.DndDrag || event == Event.DndRelease then true
      else if event == Event.Paste then
        o.value = describe(App.eventText.getBytes(UTF_8).take(App.eventLength))
        true
      else false
    }
    o

  /** FLTK's lower and upper case of a string, character by character
    * (`fl_utf_tolower`, `fl_utf_toupper`); FLTK's tables stop at U+FFFF.
    */
  def utfCase(s: String, upper: Boolean): String =
    val sb = StringBuilder()
    s.codePoints().forEach { c =>
      val m = if c > 0xffff then c else if upper then Character.toUpperCase(c) else Character.toLowerCase(c)
      sb.appendAll(Character.toChars(m))
    }
    sb.toString

  val utf8 =
    "ABCabcàèéïßîöüã123" + // latin1 / ISO-8859-1
      "\uD83D\uDE04\uD83D\uDC4D" + // emojis: grinning face with smiling eyes, thumbs up
      "."                          // final '.'
  val rToLTxt  = String(Array(1610, 1608, 1606, 1604, 1603, 1608, 1583), 0, 7)
  val rToLTxt1 = String(Array(1610, 0x20, 1608, 0x20, 1606, 0x20, 1604, 0x20, 1603, 0x20, 1608, 0x20, 1583), 0, 13)
  // Greg Ercolano's Japanese test sequence; English: "Do nothing."
  val utf8Jp = "\u4f55\u3082\u884c\u308b\u3002" // e4 bd 95, e3 82 82, e8 a1 8c, e3 82 8b, e3 80 82

  var i1, i2, i3, i4, i7, i8: Input = null
  var i5, i6: Input                 = null
  var db: Output                    = null
  var o9: Output                    = null

  def main(args: Array[String]): Unit =
    makeFontChooser()
    extraFont = Font.TimesBoldItalic

    /* setup the extra font */
    Font.set(extraFont,
      if LinktimeInfo.isWindows then " Microsoft Sans Serif"
      else if LinktimeInfo.isMac then "Monaco"
      else "-*-*-*-*-*-*-*-*-*-*-*-*-iso10646-1")

    // constants for window layout
    val IW = 240              // width of input widgets (left col.)
    val WW = IW + 10 + 5 * 75 // total window width
    val WH = 400              // window height

    mainWin = DoubleWindow(WW, WH, "Unicode Display Test")
    mainWin.begin()

    i1 = Input(5, 5, IW, 25, "")
    i1.value = utf8
    val scroll = Scroll(IW + 10, 0, 5 * 75, WH, "")

    var off     = 2
    val endList = 0x10000 / 16
    // (argv[1], a starting code point, isn't read)
    var y = off
    var stop = false
    while !stop && y < endList do
      // skip Unicode space reserved for surrogate pairs (U+D800 ... U+DFFF)
      if y == 0xd80 then // U+D800
        val bx = Frame(IW + 10, (y - off) * 25, 460, 25, "")
        bx.label = "U+D800 … U+DFFF: UTF-16 surrogate pairs"
        bx.color = Color.Yellow.lighter
        bx.box = BoxType.DownBox
        bx.align = Align.Inside | Align.Left
        y = 0xe00
        off += 127
        if y >= endList then stop = true
      if !stop then
        val buf = StringBuilder() // utf8 text
        var i   = 16 * y
        for _ <- 0 until 16 do
          buf.appendAll(Character.toChars(i)) // fl_utf8encode
          i += 1
        val bu = f"0x${y * 16}%06X" // index label
        var b  = Input(IW + 10, (y - off) * 25, 80, 25, "")
        b.textFont = Font.Courier
        b.value = bu
        b = Input(IW + 90, (y - off) * 25, 380, 25, "")
        b.textFont = extraFont
        b.value = buf.toString
        y += 1
    scroll.end()
    mainWin.resizable(scroll)

    thescroll = scroll

    i2 = Input(5, 35, IW, 25, "")
    i2.value = utfCase(utf8, upper = false) // convert UTF-8 string to lowercase

    i3 = Input(5, 65, IW, 25, "")
    i3.value = utfCase(utf8, upper = true) // convert UTF-8 string to uppercase

    val ltrTxt = "\\->e\u0302=\u00ea"
    i4 = Input(5, 90, IW, 25, "")
    i4.value = ltrTxt
    i4.textFont = extraFont

    i5 = rightLeftInput(5, 115, IW, 50)
    i5.textFont = extraFont
    i5.textSize = 30
    i5.value = rToLTxt

    i7 = Input(5, 230, IW, 25, "")
    i8 = Input(5, 260, IW, 25, "")
    i7.setCallback(i => i7Cb(i, i8))
    i7.textSize = 20
    i7.value = rToLTxt
    i7.when = CallbackTrigger.Changed

    i6 = rightLeftInput(5, 175, IW, 50)
    i6.textFont = extraFont
    i6.textSize = 30
    i6.value = rToLTxt1

    db = ucharDropBox(5, 300, IW, 30, "")
    db.textSize = 16
    db.value = "unichar drop box"

    o9 = Output(5, 330, IW, 45, "")
    o9.textFont = extraFont
    o9.textSize = 30
    o9.value = utf8Jp

    mainWin.end()
    mainWin.setCallback(_ => cbExit())

    Draw.setStatus(0, 370, 100, 30)

    mainWin.show()

    fntChooserWin.show()

    App.run()
