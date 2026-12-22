// Ported from FLTK `test/mandelbrot.cxx`, with `test/mandelbrot.h` and its UI
// `test/mandelbrot_ui.fl` (a FLUID file, translated by hand)
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/mandelbrot.cxx
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/mandelbrot.h
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/mandelbrot_ui.fl
//   Copyright 1998-2023 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import scala.scalanative.libc.{stdio, stdlib}
import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.*

/** FLTK test/mandelbrot: the Mandelbrot set, computed and drawn a line at a
  * time while the program is idle. Drag a box to zoom in, click to zoom
  * out, right-click for the Julia set at that point (a second window);
  * Ctrl-M switches between gray and color, Ctrl-P prints the window.
  * The area's `draw()` only draws its box and starts the work over: the
  * lines are drawn straight to the window from the idle callback. So the
  * screenshot, which FLTK draws into an image, shows the area black.
  *
  * Deviations: no command line (the original parses it with `Fl::args`
  * and passes it to `show`, which also titles the window with the
  * program's name, "mandelbrot"; the port sets that title). Mouse
  * coordinates go through [[DrawingArea.push]], [[DrawingArea.drag]] and
  * [[DrawingArea.release]], which the area's event hook calls with FLTK's.
  * Unlike the original's, the area's handler returns FLTK's answer for
  * enter and leave (Fl_Box takes them), which only changes the widget
  * FLTK considers under the mouse.
  */
object Mandelbrot:
  val palette: Array[Int] = Array(
    0xCC0000, 0xCA0002, 0xC90004, 0xC70006, 0xC60008, 0xC4000A, 0xC3000C, 0xC1000E, 0xBF0010, 0xBE0012,
    0xBC0014, 0xBB0016, 0xB90018, 0xB8001A, 0xB6001B, 0xB4001D, 0xB3001F, 0xB10021, 0xB00023, 0xAE0025,
    0xAD0027, 0xAB0029, 0xA9002B, 0xA8002D, 0xA6002F, 0xA50031, 0xA30033, 0xA20035, 0xA00037, 0x9E0039,
    0x9D003B, 0x9B003D, 0x9A003F, 0x980041, 0x970043, 0x950045, 0x940047, 0x920049, 0x90004B, 0x8F004D,
    0x8D004E, 0x8C0050, 0x8A0052, 0x890054, 0x870056, 0x850058, 0x84005A, 0x82005C, 0x81005E, 0x7F0060,
    0x7E0062, 0x7C0064, 0x7A0066, 0x790068, 0x77006A, 0x76006C, 0x74006E, 0x730070, 0x710072, 0x6F0074,
    0x6E0076, 0x6C0078, 0x6B007A, 0x69007C, 0x68007E, 0x660080, 0x640081, 0x630083, 0x610085, 0x600087,
    0x5E0089, 0x5D008B, 0x5B008D, 0x59008F, 0x580091, 0x560093, 0x550095, 0x530097, 0x520099, 0x50009B,
    0x4E009D, 0x4D009F, 0x4B00A1, 0x4A00A3, 0x4800A5, 0x4700A7, 0x4500A9, 0x4300AB, 0x4200AD, 0x4000AF,
    0x3F00B1, 0x3D00B3, 0x3C00B4, 0x3A00B6, 0x3800B8, 0x3700BA, 0x3500BC, 0x3400BE, 0x3200C0, 0x3100C2,
    0x2F00C4, 0x2E00C6, 0x2C00C8, 0x2A00CA, 0x2900CC, 0x2700CE, 0x2600D0, 0x2400D2, 0x2300D4, 0x2100D6,
    0x1F00D8, 0x1E00DA, 0x1C00DC, 0x1B00DE, 0x1900E0, 0x1800E2, 0x1600E4, 0x1400E6, 0x1300E7, 0x1100E9,
    0x1000EB, 0x0E00ED, 0x0D00EF, 0x0B00F1, 0x0900F3, 0x0800F5, 0x0600F7, 0x0500F9, 0x0300FB, 0x0200FD,
    0x0000FF, 0x0202FD, 0x0404FB, 0x0606F9, 0x0808F7, 0x0A0AF5, 0x0C0CF3, 0x0E0EF1, 0x1010EF, 0x1212ED,
    0x1414EB, 0x1616E9, 0x1818E7, 0x1A1AE6, 0x1B1BE4, 0x1D1DE2, 0x1F1FE0, 0x2121DE, 0x2323DC, 0x2525DA,
    0x2727D8, 0x2929D6, 0x2B2BD4, 0x2D2DD2, 0x2F2FD0, 0x3131CE, 0x3333CC, 0x3535CA, 0x3737C8, 0x3939C6,
    0x3B3BC4, 0x3D3DC2, 0x3F3FC0, 0x4141BE, 0x4343BC, 0x4545BA, 0x4747B8, 0x4949B6, 0x4B4BB4, 0x4D4DB3,
    0x4E4EB1, 0x5050AF, 0x5252AD, 0x5454AB, 0x5656A9, 0x5858A7, 0x5A5AA5, 0x5C5CA3, 0x5E5EA1, 0x60609F,
    0x62629D, 0x64649B, 0x666699, 0x686897, 0x6A6A95, 0x6C6C93, 0x6E6E91, 0x70708F, 0x72728D, 0x74748B,
    0x767689, 0x787887, 0x7A7A85, 0x7C7C83, 0x7E7E81, 0x808080, 0x81817E, 0x83837C, 0x85857A, 0x878778,
    0x898976, 0x8B8B74, 0x8D8D72, 0x8F8F70, 0x91916E, 0x93936C, 0x95956A, 0x979768, 0x999966, 0x9B9B64,
    0x9D9D62, 0x9F9F60, 0xA1A15E, 0xA3A35C, 0xA5A55A, 0xA7A758, 0xA9A956, 0xABAB54, 0xADAD52, 0xAFAF50,
    0xB1B14E, 0xB3B34D, 0xB4B44B, 0xB6B649, 0xB8B847, 0xBABA45, 0xBCBC43, 0xBEBE41, 0xC0C03F, 0xC2C23D,
    0xC4C43B, 0xC6C639, 0xC8C837, 0xCACA35, 0xCCCC33, 0xCECE31, 0xD0D02F, 0xD2D22D, 0xD4D42B, 0xD6D629,
    0xD8D827, 0xDADA25, 0xDCDC23, 0xDEDE21, 0xE0E01F, 0xE2E21D, 0xE4E41B, 0xE6E61A, 0xE7E718, 0xE9E916,
    0xEBEB14, 0xEFEF10, 0xF3F30C, 0xF7F708, 0xFBFB04, 0xFFFF00)

  /** `Fl::get_color` of each palette entry as an FLTK RGB color (looked up
    * once; the original asks for every pixel).
    */
  private lazy val paletteRgb: Array[(Int, Int, Int)] = palette.map(c => Color(c << 8).toRgb)

  def getColor(t: Float): (Int, Int, Int) =
    val index = ((1 - t) * palette.length.toFloat).toInt
    paletteRgb(index % palette.length)

  /** C's `snprintf` with one double (C and Java formats differ for %g). */
  def cformat(fmt: CString, d: Double): String = Zone {
    val buf = alloc[CChar](128)
    stdio.snprintf(buf, 128.toCSize, fmt, d)
    fromCString(buf)
  }

  /** C's `atof`: the number at the start of `s`, 0 if none. */
  def atof(s: String): Double = Zone(stdlib.atof(toCString(s)))

  /** `Drawing_Area`: an Fl_Box that computes the set into `buffer` and draws it. */
  final class DrawingArea(x: Int, y: Int, w: Int, h: Int, val owner: DrawingWindow):
    val box: Frame = Frame(x, y, w, h)
    var buffer: Array[Byte] = null
    var useColors = UseColors
    var W = w
    var H = h
    var dx, dy, dw, dh = 0 // drawing box offsets; set at the first draw, as the box type comes later
    var nextline = 0
    var drawn = 0
    var julia = false
    var iterations = 1 << DefaultIterations
    var brightness = if useColors then DefaultBrightnessColor else DefaultBrightness
    var jX, jY = 0.0
    var X, Y = 0.0
    var scale = 4.0
    var sx, sy, sw, sh = 0 // selection box
    private var (lastW, lastH) = (w, h)

    box.draw(_ => draw(), superDraw = false)
    // the hook runs first and FLTK's Fl_Box::handle only for what it declines
    box.superHandleFirst(false)
    box.handle { (_, e) =>
      e match
        case Event.Push     => push(App.eventX, App.eventY, App.eventButton); true
        case Event.Drag     => drag(App.eventX, App.eventY); true
        case Event.Released => release(); true
        case _              => false
    }
    box.resizeCallback((_, _, _, ww, hh) => resized(ww, hh))

    private def draw(): Unit =
      if dx == 0 then
        dx = box.box.dx; dy = box.box.dy; dw = box.box.dw; dh = box.box.dh
        W -= dw
        H -= dh
      Draw.drawBox(box.box, box.x, box.y, box.w, box.h, box.color)
      drawn = 0
      setIdle()

    private def window: WindowExt = box.window.get

    /** One step of work: draws a computed line, or computes the next one.
      * False once there is nothing left to do.
      */
    def idle(): Boolean =
      if !window.visible then return false
      if drawn < nextline then
        window.makeCurrent()
        val yy = drawn + box.y + dy
        if yy >= sy && yy <= sy + sh then eraseBox()
        if useColors then
          Draw.drawImage(buffer.slice(drawn * W * 3, (drawn + 1) * W * 3), box.x + dx, yy, W, 1, 3)
        else
          Draw.drawImageMono(buffer.slice(drawn * W, (drawn + 1) * W), box.x + dx, yy, W, 1, 1, W)
        drawn += 1
        return true
      val linebytes = if useColors then W * 3 else W
      if nextline < H then
        if buffer == null then buffer = new Array[Byte](linebytes * H)
        var yy = Y + (H / 2 - nextline) * scale / W
        val yi = yy
        if julia then yy = jY
        var p = nextline * linebytes
        for xi <- 0 until W do
          var xx = X + (xi - W / 2) * scale / W
          var wx = xx
          var wy = yi
          if julia then xx = jX
          var i = 0
          var done = false
          while !done do
            if i >= iterations then
              buffer(p) = 0
              if useColors then
                buffer(p + 1) = 0
                buffer(p + 2) = 0
              done = true
            else
              var t = wx * wx - wy * wy + xx
              wy = 2 * wx * wy + yy
              wx = t
              if wx * wx + wy * wy > 4 then
                t = 1 - i.toDouble / (1 << 10)
                wx = t
                if t <= 0 then t = 0 else for _ <- 0 until brightness do t *= wx
                if useColors then
                  val (r, g, b) = getColor(t.toFloat)
                  buffer(p) = r.toByte; buffer(p + 1) = g.toByte; buffer(p + 2) = b.toByte
                else buffer(p) = (255 - (254 * t).toInt).toByte
                done = true
              i += 1
          p += (if useColors then 3 else 1)
        nextline += 1
        return nextline <= H
      false

    def eraseBox(): Unit =
      window.makeCurrent()
      Draw.overlayClear()

    // the original's statics in handle()
    private var ix, iy = 0
    private var dragged = false
    private var button = 0

    def push(ex: Int, ey: Int, eventButton: Int): Unit =
      eraseBox()
      ix = ex; if ix < box.x then ix = box.x; if ix >= box.x + box.w then ix = box.x + box.w - 1
      iy = ey; if iy < box.y then iy = box.y; if iy >= box.y + box.h then iy = box.y + box.h - 1
      dragged = false
      button = eventButton

    def drag(ex: Int, ey: Int): Unit =
      dragged = true
      eraseBox()
      var x2 = ex; if x2 < box.x then x2 = box.x; if x2 >= box.x + box.w then x2 = box.x + box.w - 1
      var y2 = ey; if y2 < box.y then y2 = box.y; if y2 >= box.y + box.h then y2 = box.y + box.h - 1
      if button != 1 then { ix = x2; iy = y2 }
      else
        if ix < x2 then { sx = ix; sw = x2 - ix } else { sx = x2; sw = ix - x2 }
        if iy < y2 then { sy = iy; sh = y2 - iy } else { sy = y2; sh = iy - y2 }
        window.makeCurrent()
        Draw.overlayRect(sx, sy, sw, sh)

    def release(): Unit =
      if button == 1 then
        eraseBox()
        if dragged && sw > 3 && sh > 3 then
          X = X + (sx + sw / 2 - box.x - W / 2) * scale / W
          Y = Y + (-sy - sh / 2 + box.y + H / 2) * scale / W
          scale = sw * scale / W
        else if !dragged then
          scale = 2 * scale
          if julia then
            if scale >= 4 then
              scale = 4
              X = 0; Y = 0
          else if scale >= 2.5 then
            scale = 2.5
            X = -.75
            Y = 0
        else return
        owner.updateLabel()
        newDisplay()
      else if !julia then
        if jbrot.d == null then
          jbrot.makeWindow()
          jbrot.d.julia = true
          jbrot.d.X = 0
          jbrot.d.Y = 0
          jbrot.d.scale = 4
          jbrot.d.useColors = mbrot.d.useColors
          jbrot.updateLabel()
        jbrot.d.jX = X + (ix - box.x - W / 2) * scale / W
        jbrot.d.jY = Y + (H / 2 - iy + box.y) * scale / W
        jbrot.window.label = s"Julia ${cformat(c"%.7f", jbrot.d.jX)} ${cformat(c"%.7f", jbrot.d.jY)}"
        jbrot.window.show()
        jbrot.d.newDisplay()

    def newDisplay(): Unit =
      drawn = 0; nextline = 0
      setIdle()

    def newBuffer(): Unit =
      if buffer != null then { buffer = null; newDisplay() }

    private def resized(ww: Int, hh: Int): Unit =
      if ww != lastW || hh != lastH then
        W = ww - dw
        H = hh - dh
        if buffer != null then { buffer = null; newDisplay() }
      lastW = ww; lastH = hh

  val UseColors = false // change to true to start in color mode
  val MaxBrightness = 16
  val DefaultBrightness = 16
  val DefaultBrightnessColor = 8
  val MaxIterations = 14
  val DefaultIterations = 7

  /** `Drawing_Window`, from mandelbrot_ui.fl. */
  final class DrawingWindow:
    var window: PlainWindow = null
    var d: DrawingArea = null
    var xInput, yInput, wInput: FloatInput = null
    var brightnessSlider, iterationsSlider: Slider = null

    def makeWindow(): Unit =
      window = PlainWindow(450, 520, "")
      window.sizeRange(220, 220)
      d = DrawingArea(20, 80, 410, 430, this)
      d.box.box = BoxType.DownBox
      d.box.color = Color(0)
      d.box.selectionColor = Color(47)
      def input(x: Int, w: Int, label: String)(set: Double => Unit): FloatInput =
        val o = FloatInput(x, 15, w, 30, label)
        o.setCallback { o =>
          set(atof(o.value))
          d.newDisplay()
        }
        o.box = BoxType.ThinDownBox
        o.color = Color(48)
        o.selectionColor = Color(7)
        o.labelFont = Font.TimesBoldItalic // 11
        o.labelSize = 16
        o.textFont = Font.TimesBoldItalic
        o.textSize = 12
        o.when = CallbackTrigger.EnterKey | CallbackTrigger.Release
        o
      xInput = input(30, 125, "x:")(d.X = _)
      yInput = input(175, 125, "y:")(d.Y = _)
      wInput = input(325, 105, "w:")(d.scale = _)
      def slider(y: Int, label: String, min: Int, max: Int, value: Int)(set: Int => Unit): Slider =
        val o = Slider(80, y, 160, 15, label).withType(SliderType.Horizontal.code)
        o.setCallback { o =>
          set(o.value.toInt)
          d.newDisplay()
        }
        o.box = BoxType.ThinDownBox
        o.labelSize = 10
        o.align = Align.Left
        o.step = 1
        o.sliderSize = 0.1f
        o.setBounds(min, max)
        o.value = value
        o.sliderBox = BoxType.UpBox
        o
      brightnessSlider = slider(50, "brightness:", 0, MaxBrightness, d.brightness)(d.brightness = _)
      val help = Frame(240, 50, 190, 30, "left click: zoom out, drag: zoom in\nright click: Julia set, ctrl-M: mode, ctrl-P: Print")
      help.labelSize = 8
      help.align = Align.Right | Align.Inside
      iterationsSlider = slider(65, "iterations:", 1, MaxIterations, DefaultIterations)(n => d.iterations = 1 << n)
      window.end()
      window.resizable(d.box)

    def updateLabel(): Unit =
      xInput.value = cformat(c"%+.10f", d.X)
      yInput.value = cformat(c"%+.10f", d.Y)
      wInput.value = cformat(c"%.2g", d.scale)

  val mbrot = DrawingWindow()
  val jbrot = DrawingWindow()

  private var idles = List.empty[IdleHandle]
  private def idle(h: IdleHandle): Unit =
    if !mbrot.d.idle() && !(jbrot.d != null && jbrot.d.idle()) then
      // Fl::remove_idle(idle) removes one of the times it was added
      idles = idles.filterNot(_ eq h)
      h.remove()

  def setIdle(): Unit = idles ::= App.addIdle(idle)

  /** No idle work is left. */
  def idleDone: Boolean = idles.isEmpty

  /** `print`: the window's pixels, printed at 70%. */
  def print(o: Widget): Unit =
    val win = o.window.get
    if !win.visible then return
    win.makeCurrent()
    val imageData = Draw.readImage(0, 0, win.w, win.h) match
      case Some(d) => d
      case None    => return
    val printer = Printer()
    try
      if printer.beginJob(1).isEmpty then return
      printer.beginPage()
      printer.scale(.7f, .7f)
      Draw.drawImage(imageData, 0, 0, win.w, win.h, 3)
      printer.endPage()
      printer.endJob()
    finally printer.close()

  def toggleColor(): Unit =
    mbrot.d.useColors = !mbrot.d.useColors; mbrot.d.newBuffer()
    if jbrot.d != null then { jbrot.d.useColors = mbrot.d.useColors; jbrot.d.newBuffer() }

  var printButton: Button = null
  var colorButton: Button = null

  def main(args: Array[String]): Unit =
    mbrot.makeWindow()
    mbrot.window.begin()
    printButton = Button(0, 0, 0, 0)
    printButton.setCallback(print)
    printButton.shortcut = Shortcut.Ctrl | Shortcut('p')
    colorButton = Button(0, 0, 0, 0)
    colorButton.setCallback(_ => toggleColor())
    colorButton.shortcut = Shortcut.Ctrl | Shortcut('m')
    mbrot.window.end()

    mbrot.d.X = -.75
    mbrot.d.scale = 2.5
    mbrot.updateLabel()
    App.setVisual(Mode.Rgb)
    mbrot.window.setCallback(_ => scala.sys.exit(0))
    mbrot.window.label = "mandelbrot"
    mbrot.window.show()
    App.run()
