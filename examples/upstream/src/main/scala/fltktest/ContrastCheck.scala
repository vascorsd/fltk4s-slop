package fltktest

import java.util.Locale

import fltk.*
import harness.Find

/** Checks [[Contrast]] from outside: the 256 color buttons and their
  * labels; the label colors `fl_contrast` gives in each mode, against FLTK's
  * CIELAB formula computed here (`src/fl_contrast.cxx`); a custom contrast
  * function, called in CUSTOM mode; the level and label size sliders; the
  * gray and color sliders, and the label color output; the line a button
  * click logs; the color chooser recoloring button 255, in byte mode; the
  * LF and RC buttons. The starting state is restored at the end.
  */
object ContrastCheck extends harness.Example:
  def source = harness.Source.fltk("test/contrast.cxx")
  def run(): Unit = _root_.fltktest.Contrast.main(Array.empty)

  override def selfTest(): Unit =
    import _root_.fltktest.Contrast as P
    val term = P.term
    def lines = term.text().linesIterator.map(_.stripTrailing).filter(_.nonEmpty).toList
    val intro = lines
    def radio(l: String) = Find.labelled[RadioRoundButton](l)
    val algos            = List("none", "LEGACY", "CIELAB", "CUSTOM")
    def pickAlgo(l: String): Unit =
      algos.foreach(a => radio(a).value = a == l)
      radio(l).doCallback()
    def setSlider(s: HorValueSlider, v: Int): Unit = { s.value = v; s.doCallback() }
    val Seq(gray, red, green, blue, level, size) = P.sliders.toSeq: @unchecked
    val chooser = Find.all[ColorChooser].head

    // FLTK's fl_lightness and CIELAB contrast, written out again here
    def lightness(c: Color): Double =
      val (r, g, b) = c.toRgb
      def lin(v: Int) = math.pow(v / 255.0, 2.4)
      val y = 0.2126729 * lin(r) + 0.7151522 * lin(g) + 0.0721750 * lin(b)
      if y <= 216.0 / 24389 then y * 24389 / 27 else math.cbrt(y) * 116 - 16
    def cielab(fg: Color, bg: Color, level: Int): Color =
      val (lfg, lbg) = (lightness(fg), lightness(bg))
      if math.abs(lfg - lbg) >= level then fg else if lbg > 50 then Color.Black else Color.White
    def labelColors = P.buttons.toList.map(_.widget.labelColor)
    def bgs         = P.buttons.toList.map(_.widget.color)

    // the setup: CIELAB, its default level 39, black labels, 15 points
    assert(P.buttons.zipWithIndex.forall((b, n) => b.idx == n && b.widget.label == f"$n%03d"))
    assert(bgs == (0 until 256).map(Color(_)).toList)
    assert(radio("CIELAB").value && !radio("none").value && App.contrastMode == ContrastMode.Cielab)
    assert(level.value == 39 && App.contrastLevel == 39 && P.gLevel == 39, level.value.toString)
    assert(P.lcolor == Color.rgb(0, 0, 0) && P.colorOut.value == "00 00 00")
    assert(List(red, green, blue).forall(_.value == 0) && size.value == 15)
    assert(P.buttons.forall(b => b.ocol == P.lcolor && b.widget.labelSize == 15))
    assert(labelColors == bgs.map(cielab(P.lcolor, _, 39)), "CIELAB, level 39")
    assert(labelColors.toSet == Set(Color.rgb(0, 0, 0), Color.White), labelColors.toSet.toString)
    val v = App.apiVersion
    assert(intro.size == 7 && intro.head.startsWith(s"FLTK ${v / 10000}.${v / 100 % 100}.${v % 100} fl_contrast() test"), intro.head)
    assert(intro.head.endsWith("version 0.9.1") && intro(5).endsWith("(default: 39)."), intro.toString)
    // the chooser's mode choice: byte (mode 1), starting at white
    assert(chooser.children.collectFirst { case c: Choice => c.value } == Some(1))
    assert((chooser.r, chooser.g, chooser.b) == (1.0, 1.0, 1.0))

    // gray: all three color sliders follow, the output shows the color
    setSlider(gray, 128)
    assert(List(red, green, blue).forall(_.value == 128) && P.colorOut.value == "80 80 80")
    assert(P.lcolor == Color.rgb(128, 128, 128) && P.buttons.forall(_.ocol == P.lcolor))
    assert(labelColors == bgs.map(cielab(P.lcolor, _, 39)), "gray 128")
    // a color slider changes only its channel
    setSlider(red, 255)
    assert(P.lcolor == Color.rgb(255, 128, 128) && P.colorOut.value == "FF 80 80" && gray.value == 128)
    assert(labelColors == bgs.map(cielab(P.lcolor, _, 39)), "255, 128, 128")
    assert(labelColors.toSet == Set(P.lcolor, Color.rgb(0, 0, 0), Color.White))

    // none: every label in the chosen color, whatever the background
    pickAlgo("none")
    assert(App.contrastMode == ContrastMode.None && P.alch == "none  " && labelColors.forall(_ == P.lcolor))
    // LEGACY: its own default level, 50; only the color, black or white
    pickAlgo("LEGACY")
    assert(App.contrastMode == ContrastMode.Legacy && level.value == 50 && App.contrastLevel == 50)
    assert(labelColors.toSet.subsetOf(Set(P.lcolor, Color.Black, Color.White)) && labelColors.toSet.size == 3)
    assert(labelColors.zip(bgs).forall((c, bg) => c == P.lcolor.contrast(bg)))
    // CUSTOM: the program's dummy returns the color unchanged; another
    // function is called for each label
    pickAlgo("CUSTOM")
    assert(App.contrastMode == ContrastMode.Custom && P.alch == "CUSTOM" && labelColors.forall(_ == P.lcolor))
    var seen = Set.empty[Color]
    App.setContrastFunction { (fg, bg, _, _) => seen += bg; if bg == Color(3) then Color.Blue else fg }
    try
      P.updateLabels()
      assert(seen == bgs.toSet && labelColors == bgs.map(bg => if bg == Color(3) then Color.Blue else P.lcolor))
    finally App.setContrastFunction((fg, bg, fs, context) => P.customContrast(fg, bg, fs, context))
    P.updateLabels()
    assert(labelColors.forall(_ == P.lcolor))

    // the level slider, in CIELAB: 100 leaves only black and white
    pickAlgo("CIELAB")
    assert(level.value == 39)
    setSlider(level, 100)
    assert(App.contrastLevel == 100 && P.gLevel == 100)
    assert(labelColors == bgs.map(cielab(P.lcolor, _, 100)) && !labelColors.contains(P.lcolor))
    setSlider(level, 10)
    assert(labelColors == bgs.map(cielab(P.lcolor, _, 10)), "level 10")
    setSlider(level, 39)

    // the label size slider
    setSlider(size, 20)
    assert(P.gFs == 20 && P.buttons.forall(_.widget.labelSize == 20))
    setSlider(size, 15)
    assert(P.buttons.forall(_.widget.labelSize == 15))

    // clicking a button logs its colors, the lightnesses and the result
    def logged(n: Int): String =
      val bg  = Color(n)
      val res = cielab(P.lcolor, bg, 39)
      val (fr, fg, fb) = P.lcolor.toRgb
      val (br, bgr, bb) = bg.toRgb
      val word = if res == P.lcolor then "fg" else if res == Color.White then "WHITE" else "BLACK"
      String.format(Locale.ROOT, "[%03d] fg: %02x%02x%02x, bg: %02x%02x%02x, lfg: %6.2f, lbg: %6.2f, lc: %7.2f, CIELAB => %-5s (level =  39)",
        Integer.valueOf(n), Integer.valueOf(fr), Integer.valueOf(fg), Integer.valueOf(fb), Integer.valueOf(br),
        Integer.valueOf(bgr), Integer.valueOf(bb), java.lang.Double.valueOf(lightness(P.lcolor)),
        java.lang.Double.valueOf(lightness(bg)), java.lang.Double.valueOf(lightness(P.lcolor) - lightness(bg)), word).stripTrailing
    // one button for each outcome, and the last
    val picks = List(P.lcolor, Color.White, Color.Black).map(c => bgs.indexWhere(cielab(P.lcolor, _, 39) == c)) :+ 255
    assert(!picks.contains(-1), picks.toString)
    for n <- picks do
      P.buttons(n).widget.doCallback()
      assert(P.gSelected == n && lines.last == logged(n), s"${lines.last}\n${logged(n)}")
    assert(Set("fg", "WHITE", "BLACK").forall(w => lines.takeRight(4).exists(_.contains(s"=> $w"))), lines.takeRight(4).toString)
    // changing the algorithm logs the selected button again
    val before = lines.size
    pickAlgo("none")
    assert(lines.size == before + 1 && lines.last.startsWith("[255] ") && lines.last.endsWith("none   => fg"), lines.last)
    pickAlgo("CIELAB")
    assert(lines.last == logged(255), lines.last)

    // LF adds an empty line: the next one comes after it
    Find.labelled[Button]("LF").doCallback()
    P.buttons(255).widget.doCallback()
    val raw = term.text().linesIterator.map(_.stripTrailing).toList.reverse.dropWhile(_.isEmpty)
    assert(raw(0) == logged(255) && raw(1).isEmpty && raw(2) == logged(255), raw.take(3).toString)

    // the color chooser recolors button 255, which keeps the label color
    chooser.setRgb(30, 60, 200)
    chooser.doCallback()
    def trunc(v: Int) = (v / 255.0 * 255).toInt
    val c255 = Color.rgb(trunc(30), trunc(60), trunc(200))
    assert(P.buttons(255).widget.color == c255 && P.buttons(255).ocol == P.lcolor)
    assert(P.buttons(255).widget.labelColor == cielab(P.lcolor, c255, 39) && P.buttons(254).widget.color == Color(254))

    // RC: a random color, shown in the sliders and the output
    Find.labelled[Button]("&RC").doCallback()
    val (r, g, b) = (red.value.toInt, green.value.toInt, blue.value.toInt)
    assert(P.lcolor == Color.rgb(r, g, b) && P.colorOut.value == f"$r%02X $g%02X $b%02X")
    assert(P.buttons.forall(_.ocol == P.lcolor) && labelColors == P.buttons.toList.map(b => cielab(P.lcolor, b.widget.color, 39)))

    // back to the start
    setSlider(gray, 0)
    chooser.setRgb(255, 255, 255)
    chooser.doCallback()
    P.gSelected = -1
    term.clearScreenHome(false)
    term.clearHistory()
    intro.foreach(l => term.append(l + "\n"))
    assert(lines == intro && P.colorOut.value == "00 00 00" && labelColors == bgs.map(cielab(Color.rgb(0, 0, 0), _, 39)))
