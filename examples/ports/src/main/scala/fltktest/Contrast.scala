// Ported from FLTK `test/contrast.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/contrast.cxx
//   Copyright 2022-2024 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import java.util.Locale

import fltk.*

/** The `fl_contrast()` test: the 256 colors of FLTK's colormap as buttons,
  * each labelled in a chosen text color as `fl_contrast` adjusts it, with
  * the contrast algorithm, its level and the label size to choose, and the
  * attributes of the button clicked logged.
  *
  * Differences: cfltk has no `fl_lightness`, so the lightness values logged
  * are computed here with FLTK's formula (`src/fl_contrast.cxx`,
  * `fl_luminance` and `fl_lightness`); cfltk's `Fl_contrast` takes no
  * context or size (FLTK 1.4's algorithms ignore them, and the original
  * passes the font size as the context); and cfltk has no
  * `Fl_Color_Chooser::mode`, so the chooser's own mode choice is set to
  * "byte" (FINDINGS §9).
  */
object Contrast:
  // program version
  val version = "0.9.1"

  // class Button
  final class CButton(x: Int, y: Int, w: Int, h: Int, n: Int) extends WidgetWrapper[fltk.Button]:
    val widget: fltk.Button = fltk.Button(x, y, w, h, "")
    private val lbuf        = f"$n%03d" // private label buffer
    private var ocol_       = Color.Black // "original" (label) color
    val idx                 = n           // button index (0 - 255)
    widget.box = BoxType.ThinDownBox
    widget.label = lbuf
    widget.setCallback(_ => buttonCb(this))
    widget.color = Color(n)
    setLabelcolor(Color(n))
    widget.labelSize = 15
    widget.labelFont = Font.Helvetica
    widget.draw({ b =>
      Draw.drawBox(b.box, b.x, b.y, b.w, b.h, b.color) // draw_box()
      // draw small filled rectangle with "original" color
      Draw.setDrawColor(ocol_)
      Draw.rectf(b.x + 5, b.y + 5, 10, b.h - 10)
      // measure and draw label
      Draw.setFont(b.labelFont, b.labelSize)
      val (lw, lh) = Draw.measure(lbuf)
      Draw.setDrawColor(b.labelColor)
      Draw.drawText(lbuf, b.x + 15 + (b.w - lw - 15) / 2, b.y + b.h - (b.h - lh) / 2 - lh / 4)
      Draw.setDrawColor(Color.Black)
    }, superDraw = false)

    def setLabelcolor(col: Color): Unit =
      ocol_ = col
      widget.labelColor = calcContrast(col, widget.color, widget.labelSize)

    def ocol: Color = ocol_

  // global variables

  var term: Terminal = null

  var gLfg   = 0.0 // perceived lightness of foreground color
  var gLbg   = 0.0 // perceived lightness of background color
  var gLcref = 0.0 // calculated contrast reference (CIELAB, L*a*b*)
  var gSelected = -1 // selected button: -1 = none, 0 - 255 = valid button

  var gFs    = 15 // fontsize for button labels
  var gLevel = 0  // *init* fl_contrast_level (sensitivity)

  var gAlgo: ContrastMode = ContrastMode.Cielab // contrast algorithm
  var alch                = ""                   // algorithm as text: "LEGACY", "CIELAB" , or "CUSTOM"

  var lcolor                    = Color.Black // label color, set by slider callback
  val buttons                   = new Array[CButton](256) // array of color buttons
  val sliders                   = new Array[HorValueSlider](6) // gray, red, green, blue, level, fontsize
  var colorOut: Output          = null // color output (RRGGBB)

  // Custom contrast algorithm: currently a dummy function (returns fg).
  def customContrast(fg: Color, bg: Color, fs: Int, context: Int): Color = fg

  /** `Fl::get_color`: the color's RGB, as 0xRRGGBB00. */
  def rgb0(c: Color): Int = { val (r, g, b) = c.toRgb; (r << 24) | (g << 16) | (b << 8) }

  /** `fl_lightness` (not in cfltk): CIELAB L* of the color, 0 to 100, as
    * `src/fl_contrast.cxx` computes it.
    */
  def lightness(c: Color): Double =
    val (r, g, b) = c.toRgb
    val y = 0.2126729 * math.pow(r / 255.0, 2.4) + 0.7151522 * math.pow(g / 255.0, 2.4) +
      0.0721750 * math.pow(b / 255.0, 2.4) // fl_luminance
    if y <= 216 / 24389.0 then y * (24389 / 27.0) else math.pow(y, 1 / 3.0) * 116 - 16

  /*
    Local function to calculate the contrast and store it in some
    global variables for display purposes and logging.
   */
  def calcContrast(fg: Color, bg: Color, fs: Int): Color =
    // Compute and set global *perceived* lightness L* (Lstar) and contrast for display
    gLfg = lightness(fg)
    gLbg = lightness(bg)
    gLcref = gLfg - gLbg // perceived contrast (light on dark = positive)
    gAlgo.code match
      case 0 | 1 | 2 | 3 => fg.contrast(bg) // fl_contrast(fg, bg, fs): FLTK ignores fs
      case _             => fg

  // set all button label colors and adjust fontsize (labelsize)
  def updateLabels(): Unit =
    for i <- 0 until 256 do
      buttons(i).setLabelcolor(lcolor)
      buttons(i).widget.labelSize = gFs

  def buttonCb(b: CButton): Unit =
    gSelected = b.idx                              // selected button index
    val ocol = rgb0(b.ocol)                        // button's "original" label color (RGB0)
    val fg   = rgb0(b.widget.labelColor)           // button's label color (RGB0)
    val bg   = rgb0(b.widget.color)                // button's background color (RGB0)
    calcContrast(Color(ocol), Color(bg), gFs)      // calculate values to be displayed
    val color =                                    // calculated label color (text)
      if fg == ocol then "fg"
      else if fg == 0xffffff00 then "WHITE"
      else if fg == 0 then "BLACK"
      else ""
    term.append(String.format(Locale.ROOT, "[%s] fg: %06x, bg: %06x, lfg: %6.2f, lbg: %6.2f, lc: %7.2f, %s => %-5s",
      b.widget.label, Integer.valueOf(ocol >>> 8), Integer.valueOf(bg >>> 8), java.lang.Double.valueOf(gLfg),
      java.lang.Double.valueOf(gLbg), java.lang.Double.valueOf(gLcref), alch, color))
    if gAlgo == ContrastMode.Legacy || gAlgo == ContrastMode.Cielab then term.append(f" (level = $gLevel%3d)\n")
    else term.append("\n")

  def lfCb(): Unit = term.append("\n")

  private def showColor(w: Widget, r: Int, g: Int, b: Int): Unit =
    // update button label colors
    updateLabels()
    // output label color
    colorOut.value = f"$r%02X $g%02X $b%02X"
    w.window.foreach(_.redraw())

  // callback for color (gray and R, G, B) sliders
  def colorSliderCb(w: Widget, n: Int): Unit = // slider type: 0 = gray, 1 = color
    val (r, g, b) =
      if n == 0 then                             // gray slider
        val v = sliders(0).value.toInt
        lcolor = Color.rgb(v, v, v)              // set gray value
        sliders(1).value = v                     // set r/g/b values as well
        sliders(2).value = v
        sliders(3).value = v
        (v, v, v)
      else                                       // any color slider
        val (r, g, b) = (sliders(1).value.toInt, sliders(2).value.toInt, sliders(3).value.toInt)
        lcolor = Color.rgb(r, g, b)              // set color value
        (r, g, b)
    showColor(w, r, g, b)

  // callback for "level" and "fontsize" sliders
  def sliderCb(w: Widget, n: Int): Unit = // slider type: 1 = level, 2 = fontsize
    n match
      case 1 =>                                  // fl_contrast_level()
        gLevel = sliders(n + 3).value.toInt
        App.contrastLevel = gLevel               // set/store current contrast level
      case 2 =>                                  // 2nd slider: fontsize (labelsize)
        gFs = sliders(n + 3).value.toInt
      case _ => ()
    // update button label colors
    updateLabels()
    w.window.foreach(_.redraw())

  // callback for the "random color" button
  private var first  = true
  private var random = scala.util.Random(0)
  def rcCb(w: Widget): Unit =
    val (r, g, b) =
      if first then
        // Seed the random number generator...
        random = scala.util.Random(System.currentTimeMillis() / 1000)
        first = false
        (0, 0, 0) // initialize with black
      else (random.nextInt(256), random.nextInt(256), random.nextInt(256))

    sliders(1).value = r
    sliders(2).value = g
    sliders(3).value = b

    lcolor = Color.rgb(r, g, b) // set color value
    showColor(w, r, g, b)

  // callback for contrast algorithm (radio buttons)
  def algoCb(w: Widget | Null, v: Int): Unit =
    gAlgo = ContrastMode(v)
    v match
      case 1 => alch = "LEGACY"; App.contrastMode = ContrastMode.Legacy // legacy 1.3.x
      case 2 => alch = "CIELAB"; App.contrastMode = ContrastMode.Cielab // CIELAB L*a*b*
      case 3 => alch = "CUSTOM"; App.contrastMode = ContrastMode.Custom // custom
      case _ =>
        alch = "none  "
        App.contrastMode = ContrastMode.None
    gLevel = App.contrastLevel   // get current contrast level (per mode)
    sliders(4).value = gLevel    // set level slider value
    updateLabels()               // update all button labels

    // print selected button's attributes
    if gSelected >= 0 then buttonCb(buttons(gSelected))
    if w != null then w.window.foreach(_.redraw())

  // color chooser callback
  def colorCb(cc: ColorChooser): Unit =
    val r  = (cc.r * 255).toInt
    val g  = (cc.g * 255).toInt
    val b  = (cc.b * 255).toInt
    val c  = Color.rgb(r, g, b)
    val bt = buttons(255) // last button
    bt.widget.color = c
    bt.setLabelcolor(lcolor)
    bt.widget.redraw()

  private def slider(x: Int, y: Int, w: Int, h: Int, label: String): HorValueSlider =
    val s = HorValueSlider(x, y, w, h, label)
    s.textSize = 13
    s.align = Align.Left
    s

  def main(args: Array[String]): Unit =
    val bw = 58
    val bh = 30
    val cw = 16 * bw + 10
    val ch = 16 * bh + 10
    val ww = cw + 10
    val wh = 16 * bh + 135 + 10 + 170 /* terminal */ + 10
    val window = DoubleWindow(ww, wh, "fl_contrast test")

    var n = 0
    for y <- 0 until 16; x <- 0 until 16 do
      buttons(n) = CButton(x * bw + 10, y * bh + 10, bw, bh, n)
      buttons(n).setLabelcolor(Color(n))
      n += 1

    // sliders for label color (gray, red, green, blue)

    val sx = 10 + bw
    val sw = 5 * bw
    val sh = 25
    var sy = ch + 10

    val gray = slider(sx, sy, sw, sh, "gray")
    gray.color = Color(0xdddddd00)
    gray.value = 0
    gray.setBounds(0, 255)
    gray.setStep(1)
    gray.setCallback(w => colorSliderCb(w, 0))
    sy += sh + 10

    val red = slider(sx, sy, sw, sh, "red")
    red.color = Color.Red
    red.textColor = Color.White
    red.value = 0
    red.setBounds(0, 255)
    red.setStep(1)
    red.setCallback(w => colorSliderCb(w, 1))
    sy += sh + 5

    val green = slider(sx, sy, sw, sh, "green")
    green.color = Color.Green
    green.value = 0
    green.setBounds(0, 255)
    green.setStep(1)
    green.setCallback(w => colorSliderCb(w, 1))
    sy += sh + 5

    val blue = slider(sx, sy, sw, sh, "blue")
    blue.color = Color.Blue
    blue.textColor = Color.White
    blue.value = 0
    blue.setBounds(0, 255)
    blue.setStep(1)
    blue.setCallback(w => colorSliderCb(w, 1))

    sliders(0) = gray
    sliders(1) = red
    sliders(2) = green
    sliders(3) = blue

    // contrast algorithm selection group

    val cgx = 10 + 6 * bw + 10
    val cgy = ch + 30
    val cgw = 90
    val cgh = 100
    val abh = 25

    val cg = Group(cgx, cgy, cgw, cgh, "fl_contrast:")
    cg.align = Align.Top
    cg.box = BoxType.EngravedFrame // FL_FRAME

    val anon = RadioRoundButton(cgx, cgy, cgw, abh, "none")
    val aleg = RadioRoundButton(cgx, cgy + 25, cgw, abh, "LEGACY")
    val acie = RadioRoundButton(cgx, cgy + 50, cgw, abh, "CIELAB")
    val aapc = RadioRoundButton(cgx, cgy + 75, cgw, abh, "CUSTOM")
    acie.value = true
    anon.setCallback(w => algoCb(w, 0))
    aleg.setCallback(w => algoCb(w, 1))
    acie.setCallback(w => algoCb(w, 2))
    aapc.setCallback(w => algoCb(w, 3))

    cg.end()

    colorOut = Output(10 + 10 * bw, ch + 10, 100, 30, "label color:")
    colorOut.align = Align.Left
    colorOut.textFont = Font.Courier
    colorOut.textSize = 16
    colorOut.value = "00 00 00"

    // light blue "level" slider

    val sLevel = slider(10 + 9 * bw, red.y, 3 * bw - 15, sh, "level")
    sLevel.color = Color(231)
    sLevel.textColor = Color(224)
    sLevel.setStep(1)
    sLevel.setBounds(0, 100)
    sLevel.value = gLevel
    sLevel.setCallback(w => sliderCb(w, 1))
    sLevel.tooltip = "set contrast sensitivity level (0-100), default: 50"

    // labelsize slider

    val sFs = slider(10 + 9 * bw, green.y, 3 * bw - 15, sh, "labelsize")
    sFs.color = Color(231)
    sFs.textColor = Color(224)
    sFs.setStep(1)
    sFs.setBounds(8, 24)
    sFs.value = 15
    sFs.setCallback(w => sliderCb(w, 2))
    sFs.tooltip = "set label/text fontsize"

    sliders(4) = sLevel
    sliders(5) = sFs

    // line feed (LF) button

    val lf = fltk.Button(10 + 8 * bw, blue.y, bw, sh, "LF")
    lf.tooltip = "Click to output a linefeed to the log."
    lf.setCallback(_ => lfCb())

    // random color (R) button

    val rc = fltk.Button(10 + 8 * bw + lf.w + 2, blue.y, bw * 3 / 4, sh, "&RC")
    rc.tooltip = "Click to select a random text color."
    rc.setCallback(rcCb)

    // color chooser for field #255

    val ccx = 10 + 12 * bw
    val ccy = ch + 10
    val ccw = 4 * bw
    val cch = 120

    val colorChooser = ColorChooser(ccx, ccy, ccw, cch, "")
    colorChooser.setCallback(colorCb)
    colorChooser.label = "bg color [255] @->"
    colorChooser.setRgb(255, 255, 255) // rgb(1, 1, 1)
    // mode(1), byte mode: not in cfltk; the chooser's own mode choice does it
    colorChooser.children.collectFirst { case c: Choice => c }.foreach { c => c.value = 1; c.doCallback() }
    colorChooser.align = Align.Left | Align.Bottom

    // set contrast mode and level, update button label colors

    App.contrastMode = gAlgo
    App.setContrastFunction((fg, bg, fs, context) => customContrast(fg, bg, fs, context)) // dummy contrast function
    algoCb(acie, 2)

    // Fl_Terminal for output

    val ttx = 10
    val tty = colorChooser.y + cch + 10
    val ttw = window.w - 20
    val tth = window.h - tty - 10

    term = Terminal(ttx, tty, ttw, tth, "")
    term.color = Color.White
    term.textFgColor = Color.Black
    term.textSize = 13

    val v = App.apiVersion
    term.append(s"FLTK ${v / 10000}.${v / 100 % 100}.${v % 100} fl_contrast() test program with different contrast algorithms, version $version\n")
    term.append(" - Select a foreground (text) color with the gray or red/green/blue sliders (displayed inside each field).\n")
    term.append(" - Select an arbitrary background color for field #255 with the color chooser.\n")
    term.append(" - Select a colored field (by clicking on it) to display its attributes.\n")
    term.append(" - Select the contrast algorithm by clicking on the radio buttons.\n")
    term.append(s" - Tune the contrast algorithm with the light blue \"level\" slider (default: ${App.contrastLevel}).\n")
    term.append(" - Select a random foreground (text) color by clicking the RC button\n")

    window.resizable(term)
    window.end()
    window.show()
    rcCb(rc) // update button labels - must be called after show()
    App.run()
