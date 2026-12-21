// Ported from FLTK `test/fonts.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/fonts.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** The font demo: every font the system has, its sizes, and a sample text
  * in the chosen one. F1 opens a small editor for vector letters, which
  * Save writes out as C source.
  *
  * Differences: the editor's letters keep room for their terminator (the
  * original writes past a full one) and cover all 256 codes (the original's
  * table has 255); Save's writing is split out as [[writeFontData]]; the
  * editor window is ended (the original leaves it the current group). The
  * F1 handler runs after the window's own handling (cfltk's hooks).
  */
object Fonts:
  var form: DoubleWindow           = null
  var tile: Tile                   = null
  var vectorFontEditor: Window | Null = null

  final class FontDisplay(b: BoxType, x: Int, y: Int, w: Int, h: Int, l: String = "") extends WidgetWrapper[CustomWidget]:
    val widget: CustomWidget = CustomWidget(x, y, w, h, l)
    var font = 0
    var size = 14
    widget.box = b
    widget.draw({ d =>
      Draw.drawBox(d.box, d.x, d.y, d.w, d.h, d.color) // draw_box()
      Draw.setFont(Font(font), size)
      Draw.setDrawColor(Color.Black)
      Draw.drawTextBox(d.label, d.x + 3, d.y + 3, d.w - 6, d.h - 6, d.align)
    }, superDraw = false)

  var textobj: FontDisplay = null

  var fontobj, sizeobj: HoldBrowser = null

  var sizes: Array[Array[Int]] = Array.empty
  var pickedsize               = 14

  def fontCb(): Unit =
    var fn = fontobj.value
    if fn == 0 then return
    fn -= 1
    textobj.font = fn
    sizeobj.clear()
    val s = sizes(fn)
    val n = s.length
    if n == 0 then
      () // no sizes
    else if s(0) == 0 then
      // many sizes;
      var j = 1
      var i = 1
      while i < 64 || i < s(n - 1) do
        if j < n && i == s(j) then { sizeobj.add(s"@b$i"); j += 1 }
        else sizeobj.add(s"$i")
        i += 1
      sizeobj.select(pickedsize)
    else
      // some sizes
      var w = 0
      for i <- 0 until n do
        if s(i) <= pickedsize then w = i
        sizeobj.add(s"@b${s(i)}")
      sizeobj.select(w + 1)
    textobj.widget.redraw()

  def sizeCb(): Unit =
    val i = sizeobj.value
    if i == 0 then return
    val c = sizeobj.text(i).getOrElse("").dropWhile(ch => ch < '0' || ch > '9')
    pickedsize = c.takeWhile(_.isDigit).toIntOption.getOrElse(0) // atoi
    textobj.size = pickedsize
    textobj.widget.redraw()

  var label = ""

  var currentChar = 'A'.toInt
  // Each letter: commands, then a 0. A command below 64 is a point (x in bits
  // 3-5, y in bits 0-2), 64 ('\100') a gap between lines.
  val vec: Array[Array[Byte]] = Array.fill(256, 128)(0.toByte)

  final class LetterBox(x: Int, y: Int, w: Int, h: Int, l: String) extends WidgetWrapper[Group]:
    val widget: Group = Group(x, y, w, h, l)
    widget.draw({ g =>
      Draw.drawBox(g.box, g.x, g.y, g.w, g.h, g.color) // draw_box()
      Draw.clipped(g.x, g.y, g.w, g.h) {
        // draw_label(x(), y()-5, w(), h()-16, FL_ALIGN_CENTER): a normal label
        Draw.setFont(g.labelFont, g.labelSize)
        Draw.setDrawColor(g.labelColor)
        Draw.drawTextBox(g.label, g.x, g.y - 5, g.w, g.h - 16, Align.Center)

        Draw.setDrawColor(Color.Blue)
        Draw.setLineStyle(LineStyle.Solid | LineStyle.CapRound | LineStyle.JoinRound, 10)
        var rendering = false
        val fd        = vec(currentChar)
        var k         = 0
        var done      = false
        while !done do
          val cmd = fd(k) & 0xff
          k += 1
          if cmd == 0 then
            if rendering then
              Draw.endLine()
              rendering = false
            done = true
          else if cmd > 63 then
            if cmd == 64 && rendering then
              Draw.endLine()
              rendering = false
          else
            if !rendering then { Draw.beginLine(); rendering = true }
            val vx = (cmd & 0x38) >> 3
            val vy = cmd & 0x07
            Draw.vertex(vx * 16 + 8 + 10, vy * 32 + 16 + 10)
        Draw.setLineStyle(LineStyle.Solid, 1)

        g.drawChildren()
      }
    }, superDraw = false)

  // the end of a letter's commands (a full one keeps its terminator)
  private def end(fd: Array[Byte]): Int = fd.indexWhere(_ == 0) match
    case -1 => fd.length
    case i  => i

  def addPointCb(w: Widget, d: Int): Unit =
    val fd = vec(currentChar)
    val i  = end(fd)
    if i < fd.length - 1 then fd(i) = d.toByte
    w.parent.foreach(_.redraw())

  def addGapCb(w: Widget): Unit =
    val fd = vec(currentChar)
    val i  = end(fd)
    if i < fd.length - 1 then fd(i) = 64 // '\100'
    w.parent.foreach(_.redraw())

  def clearCb(w: Widget): Unit =
    java.util.Arrays.fill(vec(currentChar), 0.toByte)
    w.parent.foreach(_.redraw())

  // the letter's label: one byte in the original, the same code point here
  private def showChar(w: Widget): Unit =
    w.parent.flatMap(_.child(0)).foreach { c =>
      c.label = currentChar.toChar.toString // copy_label
      c.redraw()
    }

  def prevCb(w: Widget): Unit =
    currentChar = (currentChar - 1) & 0xff // unsigned char
    showChar(w)

  def nextCb(w: Widget): Unit =
    currentChar = (currentChar + 1) & 0xff
    showChar(w)

  def backCb(w: Widget): Unit =
    val fd = vec(currentChar)
    if fd(0) == 0 then return
    fd(end(fd) - 1) = 0
    w.parent.flatMap(_.child(0)).foreach(_.redraw())

  def saveCb(): Unit =
    val filename = FileDialogs.fileChooser("Save font as:", "", "") match
      case Some(f) => f
      case None    => return
    if !writeFontData(filename) then Dialog.alert("can't open file for writing")

  /** The letters 0-127 as C source, to `filename`. False if it can't be written. */
  def writeFontData(filename: String): Boolean =
    val f =
      try java.io.PrintStream(java.io.FileOutputStream(filename), false, "ISO-8859-1")
      catch case _: java.io.IOException => return false
    try
      f.print("\nstatic const char *font_data[128] = {\n  ")
      for i <- 0 until 128 do
        val fd = vec(i)
        if i >= 32 && i < 127 then f.print(s"/*${i.toChar}*/") else f.print(f"/*$i%02X*/")
        if fd(0) == 0 then f.print("0")
        else
          f.print("\"")
          for k <- 0 until end(fd) do f.print(f"\\${fd(k) & 0xff}%02o")
          f.print("\"")
        if i < 127 then f.print(", ")
        if (i & 3) == 3 then f.print("\n  ")
      f.print("};\n\n")
    finally f.close()
    !f.checkError()

  def createEditor(): Window =
    val win = DoubleWindow(400, 400, "")
    val c   = LetterBox(10, 10, 128, 256, "A")
    //c->labelfont(FL_COURIER);
    c.widget.align = Align.Center
    c.widget.labelSize = 200
    c.widget.labelColor = Color.Dark3
    c.widget.box = BoxType.DownBox
    for i <- 0 until 8; j <- 0 until 8 do
      val b = Button(i * 16 + 8 - 5 + 10, j * 32 + 16 - 5 + 10, 10, 10, "")
      b.box = BoxType.OvalBox
      b.setCallback(w => addPointCb(w, i * 8 + j))
    c.widget.end()

    var b = Button(10, 290, 70, 20, "Gap")
    b.setCallback(addGapCb)
    b = Button(90, 290, 70, 20, "Clear")
    b.setCallback(clearCb)
    b = Button(10, 315, 70, 20, "<-")
    b.setCallback(prevCb)
    b.shortcut = Shortcut.key(Key.Left)
    b = Button(90, 315, 70, 20, "->")
    b.setCallback(nextCb)
    b.shortcut = Shortcut.key(Key.Right)
    b = Button(10, 340, 70, 20, "Back")
    b.setCallback(backCb)
    b = Button(90, 340, 70, 20, "Save")
    b.setCallback(_ => saveCb())
    b.shortcut = Shortcut.Command | 's'
    win.end()
    win

  def createTheForms(): Unit =
    // create the sample string
    val sb = StringBuilder("Hello, world!\n")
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

    // create the basic layout
    form = DoubleWindow(550, 370, "")
    form.handle { (_, event) =>
      if event == Event.KeyDown && App.eventKey == Key.F(1) then
        if vectorFontEditor == null then vectorFontEditor = createEditor()
        vectorFontEditor.nn.show()
        true
      else false
    }

    tile = Tile(0, 0, 550, 370)

    val textgroup = Group(0, 0, 550, 185)
    textgroup.box = BoxType.FlatBox
    textobj = FontDisplay(BoxType.EngravedBox, 10, 10, 530, 170, label) // FL_FRAME_BOX is FL_ENGRAVED_BOX
    textobj.widget.align = Align.Top | Align.Left | Align.Inside | Align.Clip
    textobj.widget.color = Color(9)
    textobj.widget.selectionColor = Color(47)
    textgroup.resizable(textobj.widget)
    textgroup.end()

    val fontgroup = Group(0, 185, 550, 185)
    fontgroup.box = BoxType.FlatBox
    fontobj = HoldBrowser(10, 190, 390, 170)
    fontobj.box = BoxType.EngravedBox // FL_FRAME_BOX
    fontobj.color = Color(53)
    fontobj.selectionColor = Color(3)
    fontobj.setCallback(_ => fontCb())
    sizeobj = HoldBrowser(410, 190, 130, 170)
    sizeobj.box = BoxType.EngravedBox // FL_FRAME_BOX
    sizeobj.color = Color(53)
    sizeobj.selectionColor = Color(3)
    sizeobj.setCallback(_ => sizeCb())
    fontgroup.resizable(fontobj)
    fontgroup.end()

    tile.end()

    form.resizable(tile)
    form.end()

  def main(args: Array[String]): Unit =
    App.setSystemScheme() // Fl::scheme(NULL)
    App.getSystemColors()
    createTheForms()

    // For the Unicode test, get all fonts...
    val k = App.setFonts("-*")
    sizes = Array.ofDim(k)
    for i <- 0 until k do
      val (name0, bold, italic) = Font(i).fontNameAndStyle
      val name =
        if bold || italic then
          // Suppress subsequent formatting - some MS fonts have '@' in their name
          (if bold then "@b" else "") + (if italic then "@i" else "") + "@." + name0
        else name0
      fontobj.add(name)
      sizes(i) = App.getFontSizes(Font(i)).toArray
    fontobj.select(1)
    fontCb()
    form.show()
    App.run()
