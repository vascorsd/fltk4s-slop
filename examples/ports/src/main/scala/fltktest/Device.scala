// Ported from FLTK `test/device.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/device.cxx
//   Copyright 1998-2021 by Roman Kantor and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import scala.util.Using

import fltk.*

/** The device test: widgets drawing clipped rectangles, integer and
  * sub-pixel lines, line styles and transformed complex shapes, buttons
  * with images, and a panel that sends the whole window, its sub-window or a
  * group to a surface: an image surface or a screen capture shown in a new
  * window, the printer, or an SVG file the user picks.
  *
  * Left out: "Fl_Copy_Surface" (it copies to the clipboard; CLAUDE.md,
  * "Safety"); "Fl_PostScript_File_Device", "Fl_PDF_File_Surface" and
  * "Fl_Image_Surface::mask()", which cfltk doesn't have (FINDINGS §9). Their
  * buttons are there, inactive. Differences: `My_Button` draws its label
  * and image with `fl_draw(..., image)` (`draw_label()` is protected);
  * cfltk has no `Fl_Window::default_icon`, so the icon is the main window's;
  * the SVG file's writing is split out as [[writeSvg]], and a failed write
  * can't be reported (cfltk's surface doesn't return `close()`'s result).
  */
object Device:
  /** `MyWidget`: clipping and rect(f). */
  def myWidget(x: Int, y: Int): Frame =
    val f = Frame(x, y, 100, 100,
      "Clipping and rect(f):\nYellow rect.framed\nby B-Y-G-R rect. 1 p.\nthick. Your printer may \nrender very thin lines\nsurrounding \"X\"")
    f.align = Align.Top
    f.labelSize = 10
    f.draw { b => // after Fl_Box::draw()
      val (x, y, w, h) = (b.x, b.y, b.w, b.h)
      Draw.setDrawColor(Color.Red)
      Draw.rectf(x + 5, y + 5, w - 10, h - 10)
      Draw.pushClip(x + 6, y + 6, w - 12, h - 12)
      Draw.setDrawColor(Color.DarkGreen)
      Draw.rectf(x + 5, y + 5, w - 10, h - 10)
      Draw.popClip()
      Draw.setDrawColor(Color.Yellow)
      Draw.rectf(x + 7, y + 7, w - 14, h - 14)
      Draw.setDrawColor(Color.Blue)

      Draw.rect(x + 8, y + 8, w - 16, h - 16)
      Draw.pushClip(x + 25, y + 25, w - 50, h - 50)
      Draw.setDrawColor(Color.Black)
      Draw.rect(x + 24, y + 24, w - 48, h - 48)
      Draw.line(x + 27, y + 27, x + w - 27, y + h - 27)
      Draw.line(x + 27, y + h - 27, x + w - 27, y + 27)
      Draw.popClip()
    }
    f

  /** `MyWidget2`: integer primitives. */
  def myWidget2(x: Int, y: Int): Frame =
    val f = Frame(x, y, 100, 100, "Integer primitives")
    f.labelSize = 10
    f.align = Align.Top
    f.draw { b =>
      val (x, y) = (b.x, b.y)
      var d = y + 5
      while d < 48 + y do { Draw.xyline(x + 5, d, x + 48); d += 2 }

      Draw.pushClip(x + 52, y + 5, 45, 43)
      d = y + 5
      while d < 150 + y do { Draw.line(x + 52, d, x + 92, d - 40); d += 3 }
      Draw.popClip()

      Draw.setLineStyle(LineStyle.Dash)
      Draw.xyline(x + 5, y + 55, x + 48)
      Draw.setLineStyle(LineStyle.Dot)
      Draw.xyline(x + 5, y + 58, x + 48)
      Draw.setLineStyle(LineStyle.DashDot)
      Draw.xyline(x + 5, y + 61, x + 48)
      Draw.setLineStyle(LineStyle.DashDotDot)
      Draw.xyline(x + 5, y + 64, x + 48)
      Draw.setLineStyle(LineStyle.Solid, 0, Seq(7, 3, 7, 2))
      Draw.xyline(x + 5, y + 67, x + 48)

      Draw.setLineStyle(LineStyle.Solid)

      Draw.line(x + 5, y + 72, x + 25, y + 95)
      Draw.line(x + 8, y + 72, x + 28, y + 95, x + 31, y + 72)

      Draw.setDrawColor(Color.Yellow)
      Draw.polygon(x + 11, y + 72, x + 27, y + 91, x + 29, y + 72)
      Draw.setDrawColor(Color.Red)
      Draw.loop(x + 11, y + 72, x + 27, y + 91, x + 29, y + 72)

      Draw.setDrawColor(Color.Blue)
      Draw.setLineStyle(LineStyle.Solid, 6)
      Draw.loop(x + 31, y + 12, x + 47, y + 31, x + 49, y + 12)
      Draw.setLineStyle(LineStyle.Solid)

      Draw.setDrawColor(Color.rgb(200, 0, 200))
      Draw.polygon(x + 35, y + 72, x + 33, y + 95, x + 48, y + 95, x + 43, y + 72)
      Draw.setDrawColor(Color.Green)
      Draw.loop(x + 35, y + 72, x + 33, y + 95, x + 48, y + 95, x + 43, y + 72)

      Draw.setDrawColor(Color.Blue)
      Draw.yxline(x + 65, y + 63, y + 66)
      Draw.setDrawColor(Color.Green)
      Draw.yxline(x + 66, y + 66, y + 63)

      Draw.setDrawColor(Color.Blue)
      Draw.rect(x + 80, y + 55, 5, 5)
      Draw.setDrawColor(Color.Yellow)
      Draw.rectf(x + 81, y + 56, 3, 3)
      Draw.setDrawColor(Color.Black)
      Draw.point(x + 82, y + 57)

      Draw.setDrawColor(Color.Blue)
      Draw.rect(x + 56, y + 79, 24, 17)
      Draw.setDrawColor(Color.Cyan)
      Draw.rectf(x + 57, y + 80, 22, 15)
      Draw.setDrawColor(Color.Red)
      Draw.arc(x + 57, y + 80, 22, 15, 40, 270)
      Draw.setDrawColor(Color.Yellow)
      Draw.pie(x + 58, y + 81, 20, 13, 40, 270)

      Draw.setLineStyle(LineStyle.Solid)

      Draw.setDrawColor(Color.Black)
      Draw.point(x + 58, y + 58)
      Draw.setDrawColor(Color.Red)
      Draw.yxline(x + 59, y + 58, y + 59)
      Draw.setDrawColor(Color.Green)
      Draw.yxline(x + 60, y + 59, y + 58)
      Draw.setDrawColor(Color.Black)
      Draw.xyline(x + 61, y + 58, x + 62)
      Draw.setDrawColor(Color.Red)
      Draw.xyline(x + 62, y + 59, x + 61)

      Draw.setDrawColor(Color.Green)
      Draw.yxline(x + 57, y + 58, y + 59, x + 58)
      Draw.setDrawColor(Color.Blue)
      Draw.xyline(x + 58, y + 60, x + 56, y + 58)
      Draw.setDrawColor(Color.Red)
      Draw.xyline(x + 58, y + 61, x + 56, y + 63)
      Draw.setDrawColor(Color.Green)
      Draw.yxline(x + 57, y + 63, y + 62, x + 58)

      Draw.setDrawColor(Color.Blue)
      Draw.line(x + 58, y + 63, x + 60, y + 65)
      Draw.setDrawColor(Color.Black)
      Draw.line(x + 61, y + 65, x + 59, y + 63)

      Draw.setDrawColor(Color.Black)
    }
    f

  /** `MyWidget3`: sub-pixel lines. */
  def myWidget3(x: Int, y: Int): Frame =
    val f = Frame(x, y, 100, 100,
      "Sub-pixel drawing of\nlines 1.63 points apart\nOn the screen you\ncan see aliasing, the\nprinter should render\nthem properly")
    f.labelSize = 10
    f.align = Align.Top
    f.draw { b =>
      val (x, y) = (b.x, b.y)
      Draw.pushClip(x + 5, y + 5, 45, 43)
      var d = (y + 5).toDouble
      while d < 95 + y do
        Draw.beginLine()
        Draw.vertex(x + 5, d)
        Draw.vertex(x + 48, d)
        Draw.endLine()
        d += 1.63
      Draw.popClip()

      Draw.pushClip(x + 52, y + 5, 45, 43)
      d = (y + 5).toDouble
      while d < 150 + y do
        Draw.beginLine()
        Draw.vertex(x + 52, d)
        Draw.vertex(x + 92, d - 43)
        Draw.endLine()
        d += 2.3052
      Draw.popClip()
    }
    f

  /** `MyWidget4`: line styles, drawn at 3/4 size. */
  def myWidget4(x: Int, y: Int): Frame =
    val f = Frame(x, y + 10, 150, 150, "Line styles")
    f.labelSize = 10
    f.align = Align.Top
    // (color, style, dashes, the corner's coordinate)
    val S = LineStyle
    val lines: List[(Color, LineStyle, Seq[Int], Int)] = List(
      (Color.Black, S.Solid, Nil, 160), // the current color: black after Fl_Box::draw
      (Color.Red, S.Solid | S.CapFlat | S.JoinMiter, Nil, 150),
      (Color.Green, S.Solid | S.CapRound | S.JoinRound, Nil, 140),
      (Color.Blue, S.Solid | S.CapSquare | S.JoinBevel, Nil, 130),
      (Color.Black, S.Dash, Nil, 120),
      (Color.Red, S.Dash | S.CapFlat, Nil, 110),
      (Color.Green, S.Dash | S.CapRound, Nil, 100),
      (Color.Blue, S.Dash | S.CapSquare, Nil, 90),
      (Color.Black, S.Dot, Nil, 80),
      (Color.Red, S.Dot | S.CapFlat, Nil, 70),
      (Color.Green, S.Dot | S.CapRound, Nil, 60),
      (Color.Blue, S.Dot | S.CapSquare, Nil, 50),
      (Color.Black, S.DashDot | S.CapRound | S.JoinRound, Nil, 40),
      (Color.Red, S.DashDotDot | S.CapSquare | S.JoinBevel, Nil, 30),
      (Color.Green, S.DashDotDot | S.CapRound | S.JoinRound, Nil, 20),
      (Color.Blue, S.Solid, Seq(10, 3, 4, 2, 2, 1), 10))
    f.draw { b =>
      Draw.pushMatrix()
      Draw.translate(b.x, b.y)
      Draw.scale(.75, .75)
      for ((color, style, dashes, c), i) <- lines.zipWithIndex do
        if i > 0 then Draw.setDrawColor(color)
        Draw.setLineStyle(style, 5, dashes)
        Draw.beginLine()
        Draw.vertex(10, c)
        Draw.vertex(200 - c, c)
        Draw.vertex(200 - c, 190)
        Draw.endLine()
        Draw.setLineStyle(LineStyle.Solid)
      Draw.popMatrix()

      Draw.setDrawColor(Color.Black)
    }
    f

  /** `MyWidget5`: complex (double) drawings. */
  def myWidget5(x: Int, y: Int): Frame =
    val f = Frame(x, y, 230, 250,
      "Complex (double) drawings:\nBlue ellipse may not be\ncorrectly transformed\ndue to non-orthogonal\ntransformation")
    f.labelSize = 10
    f.align = Align.Top
    f.draw { b =>
      Draw.pushMatrix()

      Draw.translate(b.x, b.y)
      Draw.pushMatrix()
      Draw.multMatrix(1, 3, 0, 1, 0, -20)
      Draw.setDrawColor(Color.Green)
      Draw.beginPolygon()
      Draw.vertex(10, 10)
      Draw.vertex(100, -80)
      Draw.vertex(100, -190)
      Draw.endPolygon()

      Draw.setDrawColor(Color.Red)
      Draw.setLineStyle(LineStyle.DashDot, 7)
      Draw.beginLoop()

      Draw.vertex(10, 10)
      Draw.vertex(100, -80)
      Draw.vertex(100, -190)
      Draw.endLoop()
      Draw.setLineStyle(LineStyle.Solid)

      Draw.setDrawColor(Color.Blue)
      Draw.setLineStyle(LineStyle.Solid, 3)
      Draw.beginLoop()
      Draw.circle(60, -50, 30)
      Draw.endLoop()
      Draw.setLineStyle(LineStyle.Solid)

      Draw.popMatrix()
      Draw.scale(1.8, 1)

      Draw.setDrawColor(Color.Yellow)
      Draw.beginPolygon()
      Draw.arc2(30, 90, 20, -45, 200)
      Draw.endPolygon()

      Draw.setDrawColor(Color.Black)
      Draw.setLineStyle(LineStyle.Dash, 3)
      Draw.beginLine()
      Draw.arc2(30, 90, 20, -45, 200)
      Draw.endLine()
      Draw.setLineStyle(LineStyle.Solid)

      Draw.translate(15, 0)
      Draw.scale(1.5, 3)
      Draw.beginComplexPolygon()
      Draw.vertex(30, 70)
      Draw.arc2(45, 55, 10, 200, 90)
      Draw.arc2(55, 45, 8, -170, 20)
      Draw.vertex(60, 40)
      Draw.vertex(30, 20)
      Draw.vertex(40, 5)
      Draw.vertex(60, 25)
      //fl_vertex(50,50);
      Draw.curve(35, 30, 30, 53, 0, 35, 65, 65)
      Draw.gap()
      Draw.vertex(50, 25)
      Draw.vertex(40, 10)
      Draw.vertex(35, 20)
      Draw.endComplexPolygon()

      Draw.popMatrix()
    }
    f

  val width  = 80
  val height = 80

  /** An RGBA gradient: red, green and blue in three corners, more
    * transparent towards the middle... and opaque again at the edges.
    */
  def makeImage(): Array[Byte] =
    val image = new Array[Byte](4 * width * height)
    var p     = 0
    for y <- 0 until height do
      var yy = y.toDouble / (height - 1)
      for x <- 0 until width do
        var xx = x.toDouble / (width - 1)
        image(p) = (255 * ((1 - xx) * (1 - yy))).toInt.toByte; p += 1 // red in upper-left
        image(p) = (255 * ((1 - xx) * yy)).toInt.toByte; p += 1       // green in lower-left
        image(p) = (255 * (xx * yy)).toInt.toByte; p += 1             // blue in lower-right
        xx -= 0.5
        yy -= 0.5
        val alpha = (350 * math.sqrt(xx * xx + yy * yy)).toInt
        image(p) = (if alpha < 255 then alpha else 255).toByte; p += 1 // alpha transparency
        yy += 0.5
    image

  /** A window showing `img`, deleted (and `img` closed) when it is closed. */
  def showImage(img: Image, title: String): Window =
    val g2 = Window(img.w + 10, img.h + 10, title)
    g2.color = Color.Yellow
    val b = Frame(5, 5, img.w, img.h, "")
    b.box = BoxType.NoBox
    b.image = Some(img) // the widget keeps its copy
    g2.end()
    g2.setCallback(_ => closeTmpWin(g2, img))
    g2.show()
    g2

  def closeTmpWin(win: Window, img: Image): Unit =
    img.close() // release()
    win.delete() // Fl::delete_widget

  var target: Widget  = null
  var operation       = ""
  var w2: Window      = null
  var w3: Window      = null
  var group: Group    = null

  private def targetWindow: Option[WindowExt] = target match
    case w: WindowExt => Some(w)
    case _            => None

  def copy(): Unit =
    if operation == "Fl_Image_Surface" then
      val (ww, hh, decorated) = targetWindow match
        case Some(win) if win.parent.isEmpty => (win.decoratedW, win.decoratedH, true)
        case _                               => (target.w, target.h, false)
      val rgbSurf = ImageSurface(ww, hh, highRes = true)
      val img =
        try
          rgbSurf.drawing {
            Draw.setDrawColor(Color.Yellow); Draw.rectf(0, 0, ww, hh)
            if decorated then rgbSurf.drawDecoratedWindow(targetWindow.get)
            else rgbSurf.draw(target)
          }
          rgbSurf.image()
        finally rgbSurf.close()
      val _ = showImage(img, "Fl_Image_Surface")
      return

    // "Fl_Copy_Surface": left out (the clipboard)

    if operation == "Fl_Printer" then
      // "Fl_PostScript_File_Device", "Fl_PDF_File_Surface": not in cfltk
      Using.resource(Printer()) { p =>
        val started =
          try p.beginJob(1).isDefined
          catch case e: PrinterException => { Dialog.alert(e.getMessage); false }
        if started then
          p.beginPage()
          val win      = targetWindow
          val targetW  = win.fold(target.w)(_.decoratedW)
          val targetH  = win.fold(target.h)(_.decoratedH)
          var (w, h)   = p.printableRect
          var s, sAux  = 1f
          if targetW > w then sAux = w.toFloat / targetW
          if targetH > h then s = h.toFloat / targetH
          if sAux < s then s = sAux
          p.scale(s, s)
          val (w1, h1) = p.printableRect
          p.setOrigin(w1 / 2, h1 / 2)
          win match
            case Some(wi) => p.printWindow(wi, -targetW / 2, -targetH / 2)
            case None     => p.printWidget(target, -targetW / 2, -targetH / 2)
          p.endPage()
          p.endJob()
      }

    if operation == "Fl_SVG_File_Surface" then
      Using.resource(NativeFileChooser(FileDialogType.BrowseSaveFile)) { fnfc =>
        fnfc.title = "Save a .svg file"
        fnfc.filter = "SVG\t*.svg\n"
        fnfc.options = FileDialogOptions.SaveAsConfirm | FileDialogOptions.UseFilterExt
        if fnfc.show() == NativeFileChooser.Result.Picked then fnfc.filename.foreach(f => writeSvg(target, f))
      }

    if operation == "fl_capture_window()" then
      val win = targetWindow.getOrElse(target.window.get)
      val x   = if targetWindow.isDefined then 0 else target.x
      val y   = if targetWindow.isDefined then 0 else target.y
      Draw.captureWindowPart(win, x, y, target.w, target.h).foreach(img => showImage(img, "fl_capture_window()"))

    // "Fl_Image_Surface::mask()": not in cfltk

  /** Draws `target` into an SVG file at `path`: a window with its frame. */
  def writeSvg(target: Widget, path: String): Unit =
    val win = target match
      case w: WindowExt => Some(w)
      case _            => None
    val (ww, wh) = win.fold((target.w, target.h))(w => (w.decoratedW, w.decoratedH))
    val surface  = SvgFileSurface(ww, wh, path)
    try
      surface.drawing {
        win match
          case Some(w) => surface.drawDecoratedWindow(w)
          case None    => surface.draw(target)
      }
    finally surface.close()

  /** `My_Button`: a white X under the label and image. */
  def myButton(x: Int, y: Int, w: Int, h: Int, label: String): Button =
    val b = Button(x, y, w, h, label)
    b.draw({ b =>
      if b.typeCode != 3 then // FL_HIDDEN_BUTTON
        val col = if b.value then b.selectionColor else b.color
        val box =
          if b.value then (if b.downBox != BoxType.NoBox then b.downBox else BoxType(b.box.code | 1)) // fl_down
          else b.box
        Draw.drawBox(box, b.x, b.y, b.w, b.h, col)
        Draw.setDrawColor(Color.White)
        Draw.setLineStyle(LineStyle.Solid, 5)
        Draw.line(b.x + 15, b.y + 10, b.x + b.w - 15, b.y + b.h - 23)
        Draw.line(b.x + b.w - 15, b.y + 10, b.x + 15, b.y + b.h - 23)
        Draw.setLineStyle(LineStyle.Solid)
        // draw_label(): inside the box, label font and color, with the image
        Draw.setFont(b.labelFont, b.labelSize)
        Draw.setDrawColor(b.labelColor)
        Draw.drawTextBox(b.label, b.x + box.dx, b.y + box.dy, b.w - box.dw, b.h - box.dh, b.align, image = b.image)
    }, superDraw = false)
    b

  var bRgb, bPixmap, bBitmap: Button = null
  val operations = List("Fl_Image_Surface", "Fl_Copy_Surface", "Fl_Printer", "Fl_PostScript_File_Device",
    "Fl_PDF_File_Surface", "Fl_SVG_File_Surface", "fl_capture_window()", "Fl_Image_Surface::mask()")
  val leftOut = Map(
    "Fl_Copy_Surface"           -> "left out: it copies to the clipboard",
    "Fl_PostScript_File_Device" -> "left out: not in cfltk",
    "Fl_PDF_File_Surface"       -> "left out: not in cfltk",
    "Fl_Image_Surface::mask()"  -> "left out: not in cfltk")

  def main(args: Array[String]): Unit =
    //Fl::scheme("plastic");

    w2 = Window(500, 568, "Graphics test")

    val c2 = Group(3, 56, 494, 514, "")

    myWidget(10, 140 + 16)
    myWidget2(110, 80 + 16)
    myWidget3(220, 140 + 16)
    myWidget4(330, 70 + 16)
    myWidget5(140, 270 + 16)

    val rgb = RgbImage(makeImage(), width, height, ColorDepth.Rgba8)
    bRgb = myButton(10, 245 + 16, 100, 100, "RGB with alpha")
    bRgb.image = Some(rgb)

    bPixmap = myButton(10, 345 + 16, 100, 100, "Pixmap")
    val pixmap = XpmImage.load("assets/porsche.xpm") // pixmaps/porsche.xpm, compiled in by the original
    bPixmap.image = Some(pixmap)

    bBitmap = myButton(10, 445 + 16, 100, 100, "Bitmap")
    bBitmap.labelColor = Color.Green
    // pixmaps/sorceress.xbm: cfltk has no Fl_Bitmap constructor, so the file is loaded as Fl_XBM_Image (an Fl_Bitmap)
    Using.resource(XbmImage.load("assets/sorceress.xbm"))(img => bBitmap.image = Some(img))

    Clock(360, 230 + 16, 120, 120, "")
    val ret = ReturnButton(360, 360 + 16, 120, 30, "Return")
    ret.deactivate()
    val but1 = Button(360, 390 + 16, 30, 30, "@->|")
    but1.labelColor = Color.Dark3
    val but2 = Button(390, 390 + 16, 30, 30, "@UpArrow")
    but2.labelColor = Color.Dark3
    val but3 = Button(420, 390 + 16, 30, 30, "@DnArrow")
    but3.labelColor = Color.Dark3
    val but4 = Button(450, 390 + 16, 30, 30, "@+")
    but4.labelColor = Color.Dark3
    val but5 = Button(360, 425 + 16, 120, 30, "Hello, World")
    but5.labelFont = Font.HelveticaBoldItalic // FL_BOLD|FL_ITALIC
    but5.labelType = LabelType.Shadow
    but5.box = BoxType.RoundUpBox

    val but6 = Button(360, 460 + 16, 120, 30, "Plastic")
    but6.box = BoxType.PlasticUpBox

    group = Group(360, 495 + 16, 120, 40, "")
    group.box = BoxType.UpBox
    val inner = Group(365, 500 + 16, 110, 30, "")
    inner.box = BoxType.ThinUpFrame
    RoundButton(365, 500 + 16, 40, 30, "rad").value = true
    CheckButton(410, 500 + 16, 60, 30, "check").value = true
    inner.end()
    group.end()
    group.deactivate()

    val tx = Frame(120, 492 + 16, 230, 50,
      "Background is not printed because\nencapsulating group, which we are\n printing, has not set the box type")
    tx.box = BoxType.ShadowBox
    tx.labelSize = 12

    tx.hide()

    c2.end()

    w3 = Window(2, 5, w2.w - 10, 73, "")
    w3.box = BoxType.DownBox
    val g1 = Group(0, 0, w3.w, w3.h, "")
    for (op, i) <- operations.zipWithIndex do
      val rb = RadioRoundButton(if i % 2 == 0 then 5 else 170, 4 + 13 * (i / 2), 150, 12, op)
      rb.setCallback(w => operation = w.label)
      rb.labelSize = 12
      if i == 0 then { rb.value = true; operation = rb.label }
      leftOut.get(op).foreach { why => rb.deactivate(); rb.tooltip = why }
    g1.end()

    val g2 = Group(0, 0, w3.w, w3.h, "")
    val box = Frame(4, 55, 340, 16, "")
    box.box = BoxType.BorderBox
    box.color = Color.Light3
    var rb = RadioRoundButton(5, 57, 140, 12, "Decorated window")
    rb.labelSize = 12; rb.value = true; rb.setCallback(_ => target = w2); target = w2
    rb = RadioRoundButton(160, 57, 100, 12, "Sub-window")
    rb.labelSize = 12; rb.setCallback(_ => target = w3)
    rb = RadioRoundButton(275, 57, 60, 12, "Group")
    rb.labelSize = 12; rb.setCallback(_ => target = group)
    g2.end()
    val b4 = Button(380, (w3.h - 25) / 2, 100, 25, "GO")
    b4.setCallback(_ => copy())
    w3.end()

    w2.end()
    // Fl_Window::default_icon(rgba_icon): not in cfltk, so the main window's icon
    w2.setIcon(pixmap) // converted to an Fl_RGB_Image, as the original does
    w2.show()

    App.run()
