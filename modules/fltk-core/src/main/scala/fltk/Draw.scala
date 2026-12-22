package fltk

import scala.collection.mutable
import scala.scalanative.libc.{stdlib, string}
import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.sys.{draw => d}

/** FLTK's drawing functions (`fl_draw.H`, Rust's `fltk::draw`).
  *
  * Only valid while FLTK is drawing: inside a `draw` hook (`widget.draw(w =>
  * ...)`), between `begin`/`end` of an offscreen or image surface, or after
  * `window.makeCurrent()`. Outside of those there's no graphics context and
  * FLTK may crash. Exception: the text-measuring functions (`width`,
  * `measure`, `height`, `descent`, ...) work at any time on the GUI thread
  * (FINDINGS 4.5). Coordinates are
  * window-relative (a widget's own area is `w.x, w.y, w.w, w.h`).
  */
object Draw:
  // Pushes made through Draw and not popped yet. FLTK has no getter for its
  // stacks' depth; Callbacks.guard uses these to pop what a throwing hook
  // left pushed (FINDINGS 4.6).
  private[fltk] var clipDepth   = 0
  private[fltk] var matrixDepth = 0
  /** Pops the clip and matrix pushes made since the depths were `clip` and `matrix`. */
  private[fltk] def unwindTo(clip: Int, matrix: Int): Unit =
    while clipDepth > clip do popClip()
    while matrixDepth > matrix do popMatrix()
  // ------------------------------------------------------------- color ----
  def drawColor_=(c: Color): Unit = setDrawColor(c)
  def setDrawColor(c: Color): Unit                 = d.Fl_set_color_int(c.code.toUInt)
  def setDrawRgbColor(r: Int, g: Int, b: Int): Unit = d.Fl_set_color_rgb(r.toUByte, g.toUByte, b.toUByte)
  def drawColor: Color                             = Color(d.Fl_get_color().toInt)

  // -------------------------------------------------------------- clip ----
  def pushClip(x: Int, y: Int, w: Int, h: Int): Unit = { d.Fl_push_clip(x, y, w, h); clipDepth += 1 }
  def pushNoClip(): Unit                             = { d.Fl_push_no_clip(); clipDepth += 1 }
  def popClip(): Unit                                = { d.Fl_pop_clip(); if clipDepth > 0 then clipDepth -= 1 }
  /** Runs `body` with drawing clipped to the rectangle. */
  inline def clipped[A](x: Int, y: Int, w: Int, h: Int)(inline body: => A): A =
    pushClip(x, y, w, h)
    try body finally popClip()
  /** 0: fully clipped, 1: fully visible, 2: partly visible. */
  def notClipped(x: Int, y: Int, w: Int, h: Int): Int = d.Fl_not_clipped(x, y, w, h)
  /** The visible part of the rectangle (x, y, w, h), and whether it differs from it. */
  def clipBox(x: Int, y: Int, w: Int, h: Int): ((Int, Int, Int, Int), Boolean) =
    val a       = stackalloc[CInt](4)
    val changed = d.Fl_clip_box(x, y, w, h, a, a + 1, a + 2, a + 3) != 0
    ((a(0), a(1), a(2), a(3)), changed)
  def restoreClip(): Unit = d.Fl_restore_clip()

  // ------------------------------------------------------ lines & shapes ----
  /** Line style and width (0 = thinnest). `dashes`: on/off lengths, at most 9 pairs. */
  def setLineStyle(style: LineStyle, width: Int = 0, dashes: Seq[Int] = Nil): Unit =
    // FLTK reads dash/gap pairs up to a 0: an odd count is undefined behaviour
    require(dashes.size % 2 == 0, s"dashes come in (dash, gap) pairs, got ${dashes.size} values")
    if dashes.isEmpty then d.Fl_line_style(style.code, width, null)
    else
      val n = math.min(dashes.size, 18)
      val a = stackalloc[CChar](n + 1)
      for i <- 0 until n do a(i) = math.max(1, math.min(255, dashes(i))).toByte
      a(n) = 0.toByte
      d.Fl_line_style(style.code, width, a)
  def point(x: Int, y: Int): Unit                                  = d.Fl_point(x, y)
  def rect(x: Int, y: Int, w: Int, h: Int): Unit                   = d.Fl_rect(x, y, w, h)
  def rectWithColor(x: Int, y: Int, w: Int, h: Int, c: Color): Unit = d.Fl_rect_with_color(x, y, w, h, c.code.toUInt)
  def focusRect(x: Int, y: Int, w: Int, h: Int): Unit              = d.Fl_focus_rect(x, y, w, h)
  def rectf(x: Int, y: Int, w: Int, h: Int): Unit                  = d.Fl_rectf(x, y, w, h)
  def rectfWithColor(x: Int, y: Int, w: Int, h: Int, c: Color): Unit = d.Fl_rectf_with_color(x, y, w, h, c.code.toUInt)
  def rectfWithRgb(x: Int, y: Int, w: Int, h: Int, r: Int, g: Int, b: Int): Unit =
    d.Fl_rectf_with_rgb(x, y, w, h, r.toUByte, g.toUByte, b.toUByte)
  def roundedRect(x: Int, y: Int, w: Int, h: Int, radius: Int): Unit  = d.Fl_rounded_rect(x, y, w, h, radius)
  def roundedRectf(x: Int, y: Int, w: Int, h: Int, radius: Int): Unit = d.Fl_rounded_rectf(x, y, w, h, radius)
  def line(x1: Int, y1: Int, x2: Int, y2: Int): Unit                 = d.Fl_line(x1, y1, x2, y2)
  def line(x1: Int, y1: Int, x2: Int, y2: Int, x3: Int, y3: Int): Unit = d.Fl_line2(x1, y1, x2, y2, x3, y3)
  def loop(x1: Int, y1: Int, x2: Int, y2: Int, x3: Int, y3: Int): Unit = d.Fl_loop(x1, y1, x2, y2, x3, y3)
  def loop(x1: Int, y1: Int, x2: Int, y2: Int, x3: Int, y3: Int, x4: Int, y4: Int): Unit =
    d.Fl_loop2(x1, y1, x2, y2, x3, y3, x4, y4)
  def polygon(x1: Int, y1: Int, x2: Int, y2: Int, x3: Int, y3: Int): Unit = d.Fl_polygon(x1, y1, x2, y2, x3, y3)
  def polygon(x1: Int, y1: Int, x2: Int, y2: Int, x3: Int, y3: Int, x4: Int, y4: Int): Unit =
    d.Fl_polygon2(x1, y1, x2, y2, x3, y3, x4, y4)
  def xyline(x: Int, y: Int, x1: Int): Unit  = d.Fl_xyline(x, y, x1)
  def yxline(x: Int, y: Int, y1: Int): Unit  = d.Fl_yxline(x, y, y1)
  /** Arc/ellipse outline inside the box, angles in degrees counter-clockwise from 3 o'clock. */
  def arc(x: Int, y: Int, w: Int, h: Int, a1: Double, a2: Double): Unit = d.Fl_arc(x, y, w, h, a1, a2)
  /** Filled pie slice. */
  def pie(x: Int, y: Int, w: Int, h: Int, a1: Double, a2: Double): Unit = d.Fl_pie(x, y, w, h, a1, a2)
  /** A filled circle of diameter `diameter` at (x, y) top-left. */
  def drawCircle(x: Int, y: Int, diameter: Int, c: Color): Unit = d.Fl_draw_circle(x, y, diameter, c.code.toUInt)
  def drawCheck(x: Int, y: Int, w: Int, h: Int, c: Color): Unit = d.Fl_draw_check(x, y, w, h, c.code.toUInt)
  /** Draws a box type (as widgets do for their background). */
  def drawBox(box: BoxType, x: Int, y: Int, w: Int, h: Int, c: Color): Unit =
    d.Fl_draw_box(box.code, x, y, w, h, c.code.toUInt)

  // ------------------------------------------------- complex shapes ----
  // Vertex-based drawing, with the current transformation applied.
  def beginPoints(): Unit         = d.Fl_begin_points()
  def beginLine(): Unit           = d.Fl_begin_line()
  def beginLoop(): Unit           = d.Fl_begin_loop()
  def beginPolygon(): Unit        = d.Fl_begin_polygon()
  def beginComplexPolygon(): Unit = d.Fl_begin_complex_polygon()
  def vertex(x: Double, y: Double): Unit = d.Fl_vertex(x, y)
  def curve(x0: Double, y0: Double, x1: Double, y1: Double, x2: Double, y2: Double, x3: Double, y3: Double): Unit =
    d.Fl_curve(x0, y0, x1, y1, x2, y2, x3, y3)
  /** Arc of a circle (for use between begin/end), angles in degrees. */
  def arc2(x: Double, y: Double, r: Double, start: Double, end: Double): Unit = d.Fl_arc2(x, y, r, start, end)
  def circle(x: Double, y: Double, r: Double): Unit = d.Fl_circle(x, y, r)
  def gap(): Unit                = d.Fl_gap()
  def endPoints(): Unit          = d.Fl_end_points()
  def endLine(): Unit            = d.Fl_end_line()
  def endLoop(): Unit            = d.Fl_end_loop()
  def endPolygon(): Unit         = d.Fl_end_polygon()
  def endComplexPolygon(): Unit  = d.Fl_end_complex_polygon()

  // ---------------------------------------------------- transformations ----
  def pushMatrix(): Unit                        = { d.Fl_push_matrix(); matrixDepth += 1 }
  def popMatrix(): Unit                         = { d.Fl_pop_matrix(); if matrixDepth > 0 then matrixDepth -= 1 }
  /** Runs `body` with its own copy of the transformation matrix. */
  inline def withMatrix[A](inline body: => A): A =
    pushMatrix()
    try body finally popMatrix()
  def scale(x: Double, y: Double): Unit        = d.Fl_scale(x, y)
  def scale(f: Double): Unit                    = d.Fl_scale2(f)
  def translate(x: Double, y: Double): Unit     = d.Fl_translate(x, y)
  def rotate(degrees: Double): Unit             = d.Fl_rotate(degrees)
  def multMatrix(a: Double, b: Double, c: Double, dd: Double, x: Double, y: Double): Unit =
    d.Fl_mult_matrix(a, b, c, dd, x, y)
  def transformX(x: Double, y: Double): Double  = d.Fl_transform_x(x, y)
  def transformY(x: Double, y: Double): Double  = d.Fl_transform_y(x, y)
  def transformDx(x: Double, y: Double): Double = d.Fl_transform_dx(x, y)
  def transformDy(x: Double, y: Double): Double = d.Fl_transform_dy(x, y)
  def transformedVertex(x: Double, y: Double): Unit = d.Fl_transformed_vertex(x, y)

  // --------------------------------------------------------------- text ----
  def setFont(f: Font, size: Int): Unit = { d.Fl_set_draw_font(f.code, size); fontReady = true }
  // FLTK 1.4.5 on macOS measures through a font descriptor that exists only
  // once a font was set: measuring before that (layout code at startup) crashes
  // (fixed on FLTK master, d2552f83; regress/measure_before_font). Setting the
  // current font again is harmless, so the measuring functions do it once.
  // FLTK starts with size 0 (src/Fl_Graphics_Driver.cxx#L49), which the X11
  // driver ignores (no font, so `width` is -1): then FLTK's default size,
  // FL_NORMAL_SIZE (14 unless the program changed it, src/Fl_Widget.cxx#L107).
  private var fontReady = false
  private def readyFont(): Unit =
    if !fontReady then
      App.checkThread()
      val size = d.Fl_size()
      d.Fl_set_draw_font(d.Fl_font(), if size > 0 then size else fltk.sys.fl.Fl_font_size())
      fontReady = true
  def font: Font                        = Font(d.Fl_font())
  def size: Int                         = d.Fl_size()
  /** Recommended line spacing for the current font. */
  def height: Int                       = { readyFont(); d.Fl_height() }
  def descent: Int                      = { readyFont(); d.Fl_descent() }
  def width(s: String): Double          = { readyFont(); Zone(d.Fl_width(toCString(s))) }
  def charWidth(c: Int): Double         = { readyFont(); d.Fl_width3(c.toUInt) }
  /** Exact ink box of the text: (dx, dy, w, h) relative to the drawing origin. */
  def textExtents(s: String): (Int, Int, Int, Int) =
    readyFont()
    val a = stackalloc[CInt](4)
    Zone(d.Fl_text_extents(toCString(s), a, a + 1, a + 2, a + 3))
    (a(0), a(1), a(2), a(3))
  /** Size of the text as `drawText` would lay it out, wrapping at `wrapWidth` (0 = no wrap). */
  def measure(s: String, wrapWidth: Int = 0, drawSymbols: Boolean = true): (Int, Int) =
    readyFont()
    val a = stackalloc[CInt](2)
    a(0) = wrapWidth; a(1) = 0
    Zone(d.Fl_measure(toCString(s), a, a + 1, if drawSymbols then 1 else 0))
    (a(0), a(1))
  /** Text with its baseline starting at (x, y). */
  def drawText(s: String, x: Int, y: Int): Unit = Zone(d.Fl_draw(toCString(s), x, y))
  /** Rotated text (degrees counter-clockwise). */
  def drawTextAngled(angle: Int, s: String, x: Int, y: Int): Unit = Zone(d.Fl_draw2(angle, toCString(s), x, y))
  /** Text aligned inside a box, with `@` symbols and line breaks (like labels).
    * With an `image`, the image is placed with the text as a label's would be
    * (`fl_draw(str, x, y, w, h, align, img)`: by default above the text), which
    * is how a draw hook can draw its widget's label and image: FLTK's
    * `draw_label()` is protected (docs/FINDINGS.md §9).
    */
  def drawTextBox(s: String, x: Int, y: Int, w: Int, h: Int, align: Align, drawSymbols: Boolean = true,
      image: Option[Image] = None): Unit =
    Zone {
      // cfltk reads the image through this pointer unconditionally (`*img`):
      // it must point at an image or NULL, not be NULL itself.
      val img = alloc[Ptr[Byte]]()
      image.foreach(i => !img = i.imagePtr.asInstanceOf[Ptr[Byte]])
      d.Fl_draw5(toCString(s), x, y, w, h, align.code, img, if drawSymbols then 1 else 0)
    }
  def drawRtl(s: String, x: Int, y: Int): Unit =
    Zone(d.Fl_rtl_draw(toCString(s), strlenBytes(s), x, y))

  /** A box drawn with FLTK's gray-ramp letters (see `fl_frame`), e.g. "AAWWHHTT". */
  def frame(s: String, x: Int, y: Int, w: Int, h: Int): Unit = Zone(d.Fl_frame(toCString(s), x, y, w, h))
  def frame2(s: String, x: Int, y: Int, w: Int, h: Int): Unit = Zone(d.Fl_frame2(toCString(s), x, y, w, h))

  // ------------------------------------------------------------ images ----
  /** Draws raw pixels: `depth` bytes per pixel (1 gray, 2 gray+alpha, 3 RGB, 4 RGBA),
    * rows of `lineBytes` (0 = w * depth). The buffer is only read during the call.
    */
  def drawImage(pixels: Array[Byte], x: Int, y: Int, w: Int, h: Int, depth: Int, lineBytes: Int = 0): Unit =
    val needed = (if lineBytes == 0 then w * depth else lineBytes) * (h - 1) + w * depth
    require(pixels.length >= needed, s"need $needed bytes, got ${pixels.length}")
    d.Fl_draw_image(pixels.at(0).asInstanceOf[Ptr[CUnsignedChar]], x, y, w, h, depth, lineBytes)
  def canDoAlphaBlending: Boolean = d.Fl_can_do_alpha_blending() != 0

  // ------------------------------------------------------------- misc ----
  /** The label FLTK shows for a shortcut, e.g. "Ctrl+S" / "⌘S". */
  def shortcutLabel(s: Shortcut): String = { val c = d.Fl_shortcut_label(s.code.toUInt); if c == null then "" else fromCString(c) }
  def overlayRect(x: Int, y: Int, w: Int, h: Int): Unit = d.Fl_overlay_rect(x, y, w, h)
  def overlayClear(): Unit = d.Fl_overlay_clear()
  /** FLTK's color picker over the colormap (modal). */
  def showColormap(old: Color): Color = { App.checkThread(); Color(d.Fl_show_colormap(old.code.toUInt).toInt) }

  // ---------------------------------------------- more lines & colors ----
  /** Sets the color from 0xRRGGBB. */
  def setDrawHexColor(hex: Int): Unit = setDrawRgbColor((hex >> 16) & 0xff, (hex >> 8) & 0xff, hex & 0xff)
  /** Horizontal then vertical line: (x, y) to (x1, y), then to (x1, y2). */
  def xyline(x: Int, y: Int, x1: Int, y2: Int): Unit          = d.Fl_xyline2(x, y, x1, y2)
  def xyline(x: Int, y: Int, x1: Int, y2: Int, x3: Int): Unit = d.Fl_xyline3(x, y, x1, y2, x3)
  def yxline(x: Int, y: Int, y1: Int, x2: Int): Unit          = d.Fl_yxline2(x, y, y1, x2)
  def yxline(x: Int, y: Int, y1: Int, x2: Int, y3: Int): Unit = d.Fl_yxline3(x, y, y1, x2, y3)

  /** Rust's `draw_rbox`: a rounded box (outline or filled) with corners of at
    * most `maxRadius`, drawn as a polygon (so it follows transformations).
    */
  def drawRbox(x: Int, y: Int, w: Int, h: Int, maxRadius: Int, fill: Boolean, c: Color): Unit =
    val offset = Array(0.0, 0.07612, 0.29289, 0.61732, 1.0)
    var rs     = math.min(math.min(w * 2 / 5, h * 2 / 5), math.max(0, maxRadius))
    if rs == 5 then rs = 4
    if rs == 7 then rs = 8
    val (fx, fy, fw, fh, r) = (x.toDouble, y.toDouble, w.toDouble, h.toDouble, rs.toDouble)
    val old = drawColor
    val n   = offset.length
    setDrawColor(c)
    if fill then beginPolygon() else beginLoop()
    for i <- 0 until n do vertex(0.5 + fx + offset(n - i - 1) * r, 0.5 + fy + offset(i) * r)
    for i <- 0 until n do vertex(0.5 + fx + offset(i) * r, 0.5 + fy + fh - 1 - offset(n - i - 1) * r)
    for i <- 0 until n do vertex(0.5 + fx + fw - 1 - offset(n - i - 1) * r, 0.5 + fy + fh - 1 - offset(i) * r)
    for i <- 0 until n do vertex(0.5 + fx + fw - 1 - offset(i) * r, 0.5 + fy + offset(n - i - 1) * r)
    if fill then endPolygon() else endLoop()
    setDrawColor(old)

  // ------------------------------------------------------- clip regions ----
  /** The current clip region (platform specific), if any. Only valid while drawing. */
  def clipRegion: Option[Region] = { val r = d.Fl_clip_region(); if r == null then None else Some(Region(r)) }
  /** Replaces the current clip region (`None`: no clipping). */
  def clipRegion_=(r: Option[Region]): Unit = setClipRegion(r)
  def setClipRegion(r: Option[Region]): Unit = d.Fl_set_clip_region(r.fold(null)(_.ptr))

  // ----------------------------------------------------------- more text ----
  /** The first `n` bytes of `s`, as `drawText` would. */
  def drawTextN(s: String, n: Int, x: Int, y: Int): Unit =
    Zone { val c = toCString(s); d.Fl_draw3(c, math.max(0, math.min(n, strlenBytes(s))), x, y) }
  /** Text aligned in a box, without `@` symbols (cfltk's `Fl_draw_text2`, Rust's `draw_text2`). */
  def drawText2(s: String, x: Int, y: Int, w: Int, h: Int, align: Align): Unit =
    Zone(d.Fl_draw_text2(toCString(s), x, y, w, h, align.code))
  /** Width of the first `n` bytes of `s`. */
  def width2(s: String, n: Int): Double =
    readyFont()
    Zone { val c = toCString(s); d.Fl_width2(c, math.max(0, math.min(n, strlenBytes(s)))) }
  /** Line height of `font` at `size` (FLTK's `fl_height(font, size)`). */
  def fontHeight(font: Font, size: Int): Int = d.Fl_set_height(font.code, size)

  /** FLTK's `fl_expand_text`: lays out the first line of `text` the way
    * labels are drawn (tabs expanded, `@@` and control characters handled),
    * up to `maxWidth` pixels when `wrap` is true. Returns the line, the text
    * left for the next lines, and the line's width in the current font.
    */
  def expandText(text: String, maxWidth: Double = 0, wrap: Boolean = false, drawSymbols: Boolean = true): (String, String, Double) =
    App.checkThread()
    Zone {
      val from = toCString(text)
      val max  = 8 * strlenBytes(text) + 64 // a tab expands to up to 8 spaces
      val buf  = alloc[CChar](max)
      val n    = alloc[CInt](1)
      val wd   = alloc[CDouble](1)
      val rest = d.Fl_expand_text(from, buf, max, maxWidth, n, wd, if wrap then 1 else 0, if drawSymbols then 1 else 0)
      if rest == null then ("", text, 0.0) // no graphics driver yet
      else
        val line = new Array[Byte](!n)
        if !n > 0 then { val _ = string.memcpy(line.at(0), buf, (!n).toCSize) }
        (String(line, "UTF-8"), fromCString(rest), !wd)
    }

  // -------------------------------------------------- more image drawing ----
  /** Like [[drawImage]], but only each pixel's first byte is drawn, as gray. */
  def drawImageMono(pixels: Array[Byte], x: Int, y: Int, w: Int, h: Int, depth: Int = 1, lineBytes: Int = 0): Unit =
    require(w > 0 && h > 0 && depth >= 1 && lineBytes >= 0, s"bad image ${w}x$h depth $depth ld $lineBytes")
    val needed = (if lineBytes == 0 then w * depth else lineBytes).toLong * (h - 1) + w * depth
    require(pixels.length >= needed, s"need $needed bytes, got ${pixels.length}")
    d.Fl_draw_image_mono(pixels.at(0).asInstanceOf[Ptr[CUnsignedChar]], x, y, w, h, depth, lineBytes)

  /** Shows `pixels` (RGBA, `w * h * 4` bytes for the widget's current size)
    * as the widget's content, scaled to it (Rust's `draw_rgba`). Copied now:
    * later changes to the array don't show, see the [[PixelBuffer]] overload.
    * This is the widget's draw hook: it replaces any `widget.draw { ... }`.
    */
  def drawRgba(widget: Widget, pixels: Array[Byte]): Unit = framebuffer(widget, pixels, ColorDepth.Rgba8)
  def drawRgb(widget: Widget, pixels: Array[Byte]): Unit  = framebuffer(widget, pixels, ColorDepth.Rgb8)
  /** Shows the live contents of `buf` (RGBA for the widget's current size)
    * as the widget's content (Rust's `draw_rgba_nocopy`, made safe: the hook
    * keeps the buffer reachable and fails cleanly once it's closed). Change
    * the pixels, then `redraw()`.
    */
  def drawRgba(widget: Widget, buf: PixelBuffer): Unit = framebuffer(widget, buf, ColorDepth.Rgba8)
  def drawRgb(widget: Widget, buf: PixelBuffer): Unit  = framebuffer(widget, buf, ColorDepth.Rgb8)

  private def framebuffer(widget: Widget, pixels: Array[Byte], depth: ColorDepth): Unit =
    val img = RgbImage(pixels, widget.w, widget.h, depth)
    widget.onDelete(() => img.close())
    widget.draw { wd =>
      img.scale(wd.w, wd.h, proportional = false, canExpand = true)
      img.draw(wd.x, wd.y, wd.w, wd.h)
    }
  private def framebuffer(widget: Widget, buf: PixelBuffer, depth: ColorDepth): Unit =
    val (fw, fh) = (widget.w, widget.h)
    widget.draw { wd =>
      val img = RgbImage.fromBuffer(buf, fw, fh, depth)
      try
        img.scale(wd.w, wd.h, proportional = false, canExpand = true)
        img.draw(wd.x, wd.y, wd.w, wd.h)
      finally img.close()
    }

  /** Draws XPM lines (see [[Pixmap]]) at (x, y); `bg` replaces transparent
    * pixels where FLTK can't do transparency. False if FLTK can't parse them.
    */
  def drawPixmap(xpm: Seq[String], x: Int, y: Int, bg: Color = Color.Gray0): Boolean =
    val rows = ImageIO.validateXpm(xpm)
    Zone(d.Fl_draw_pixmap(ImageIO.xpmLines(xpm, rows), x, y, bg.code) != 0)
  /** (width, height) of XPM lines. */
  def measurePixmap(xpm: Seq[String]): (Int, Int) =
    App.checkThread()
    val rows = ImageIO.validateXpm(xpm)
    Zone {
      val a = alloc[CInt](2)
      val _ = d.Fl_measure_pixmap2(ImageIO.xpmLines(xpm, rows), a, a + 1)
      (a(0), a(1))
    }

  // ------------------------------------------------ reading pixels back ----
  /** Reads back pixels of the current drawing target: a window, an
    * [[Offscreen]] or an [[ImageSurface]] (FLTK's `fl_read_image`). Returns
    * `w * h * 3` bytes of RGB, or RGBA with every alpha set to `alpha` when
    * it isn't 0; None if FLTK can't.
    */
  def readImage(x: Int, y: Int, w: Int, h: Int, alpha: Int = 0): Option[Array[Byte]] =
    App.checkThread()
    require(w > 0 && h > 0, s"bad size ${w}x$h")
    // FLTK copies into our buffer and frees its own. (With a NULL buffer it
    // would return one allocated with new[], to be freed with C++ delete[].)
    val out = new Array[Byte](w * h * (if alpha != 0 then 4 else 3))
    val r   = d.Fl_read_image(out.at(0).asInstanceOf[Ptr[CUnsignedChar]], x, y, w, h, alpha)
    // FLTK only fills in `alpha` when it converts from RGB; a platform read
    // that is already RGBA (macOS image surfaces) keeps its own alpha (0).
    if r != null && alpha != 0 then
      var i = 3
      while i < out.length do { out(i) = alpha.toByte; i += 4 }
    Option.when(r != null)(out)
  /** [[readImage]] as an owned RGB image. */
  def captureImage(x: Int, y: Int, w: Int, h: Int): Option[RgbImage] =
    readImage(x, y, w, h).map(RgbImage(_, w, h, ColorDepth.Rgb8))

  /** Part of a shown window, as an owned RGB image (Rust's `capture_window_part`).
    *
    * Not via cfltk's `Fl_capture_window_part`: it returns `tmp->data()`,
    * which for an `Fl_RGB_Image` is the address of its array pointer rather
    * than the pixels, and leaks the image. This makes the window current and
    * reads it back.
    *
    * On X11, FLTK reads a double window from its back buffer, which it makes
    * when it first draws the window: before that, `fl_read_image`
    * dereferences NULL (FINDINGS 15.3). So this first waits until the window
    * is exposed, and lets FLTK draw it. None for a window not shown, or
    * hidden (iconized).
    */
  def captureWindowPart(win: WindowExt, x: Int, y: Int, w: Int, h: Int): Option[RgbImage] =
    App.checkThread()
    if !win.shown || !win.visible then None
    else
      win.waitForExpose()
      App.flush()
      win.makeCurrent()
      captureImage(x, y, w, h)
  def captureWindow(win: WindowExt): Option[RgbImage] = captureWindowPart(win, 0, 0, win.w, win.h)
  /** The top-left w x h pixels of an offscreen. */
  def captureOffscreen(offs: Offscreen, w: Int, h: Int): Option[RgbImage] = offs.drawing(captureImage(0, 0, w, h))

  // ------------------------------------------------------------- symbols ----
  /** Adds a symbol for labels, used as `@name` (FLTK's `fl_add_symbol`).
    * `draw` gets the label color and draws in the square -1..1 (with
    * `vertex` & co: FLTK has set the transformation to the label's box).
    * Re-adding a name replaces its drawing. `scalable`: whether the size
    * modifiers of `@` labels apply. False when the symbol table is full.
    */
  def addSymbol(name: String, scalable: Boolean = true)(draw: Color => Unit): Boolean =
    App.checkThread()
    require(name.nonEmpty && !name.contains('\u0000'), "bad symbol name")
    Symbols.add(name, scalable, draw)

  // -------------------------------------------------------------- cursor ----
  /** Sets the mouse cursor of the current window (prefer `window.setCursor(...)`). */
  def setCursor(c: Cursor): Unit = { App.checkThread(); d.Fl_set_cursor(c.code) }
  def setCursorWithColor(c: Cursor, fg: Color, bg: Color): Unit =
    App.checkThread(); d.Fl_set_cursor2(c.code, fg.code, bg.code)

  // -------------------------------------------------------- input method ----
  /** Tells input methods where the text cursor is (FLTK's `fl_set_spot`). */
  def setSpot(font: Font, size: Int, x: Int, y: Int, w: Int, h: Int, win: Option[WindowExt] = None): Unit =
    App.checkThread(); d.Fl_set_spot(font.code, size, x, y, w, h, win.fold(null)(_.raw.asInstanceOf[Ptr[Byte]]))
  def resetSpot(): Unit = { App.checkThread(); d.Fl_reset_spot() }
  def setStatus(x: Int, y: Int, w: Int, h: Int): Unit = { App.checkThread(); d.Fl_set_status(x, y, w, h) }

  // --------------------------------------------------------------- scale ----
  /** Turns off FLTK's GUI scaling for the drawing that follows (one unit =
    * one pixel); returns the previous scale, for [[restoreScale]].
    */
  def overrideScale(): Float = d.Fl_override_scale()
  def restoreScale(s: Float): Unit = d.Fl_restore_scale(s)
  /** Runs `body` with GUI scaling turned off. */
  inline def unscaled[A](inline body: => A): A =
    val s = overrideScale()
    try body finally restoreScale(s)

/** A platform clip region (FLTK's `Fl_Region`), from [[Draw.clipRegion]]. */
final class Region private[fltk] (private[fltk] val ptr: Ptr[Byte])

/** An offscreen drawing buffer (FLTK's `Fl_Offscreen`, Rust's
  * `draw::Offscreen`): draw into it between `begin()`/`end()` (or inside
  * `drawing { }`), and copy it to a window in a `draw` hook with `copy`.
  * Must be closed. GUI thread only.
  */
final class Offscreen(width: Int, height: Int) extends AutoCloseable:
  App.checkThread() // also opens the display, which fl_create_offscreen needs
  require(width > 0 && height > 0, s"bad size ${width}x$height")
  // FLTK's rescale replaces the handle in place: keep it in C memory.
  private var cell = stdlib.calloc(1.toCSize, sizeof[Ptr[Byte]]).asInstanceOf[Ptr[Ptr[Byte]]]
  !cell = d.Fl_create_offscreen(width, height)
  if !cell == null then
    stdlib.free(cell.asInstanceOf[Ptr[Byte]])
    throw IllegalStateException(s"cannot create a ${width}x$height offscreen")
  private var depth = 0 // begin() nesting

  def isValid: Boolean = cell != null
  private def handle: Ptr[Byte] =
    App.checkThread()
    if cell == null then throw IllegalStateException("Offscreen was already closed")
    !cell

  /** Sends drawing to the offscreen until `end()`. */
  def begin(): Unit = { d.Fl_begin_offscreen(handle); depth += 1 }
  /** Sends drawing back where it went before `begin()`. */
  def end(): Unit =
    val _ = handle
    if depth == 0 then throw IllegalStateException("Offscreen.end() without begin()")
    d.Fl_end_offscreen()
    depth -= 1
  /** Runs `body` drawing into the offscreen. */
  def drawing[A](body: => A): A = { begin(); try body finally end() }
  /** Copies its (srcX, srcY, w, h) part to (x, y) of the current drawing target. */
  def copy(x: Int, y: Int, w: Int, h: Int, srcX: Int = 0, srcY: Int = 0): Unit =
    d.Fl_copy_offscreen(x, y, w, h, handle, srcX, srcY)
  /** Adapts it to a changed GUI scale, keeping its content (not while drawing into it). */
  def rescale(): Unit =
    val _ = handle
    if depth > 0 then throw IllegalStateException("Offscreen.rescale() between begin() and end()")
    d.Fl_rescale_offscreen(cell)
  /** The `Fl_Offscreen` handle, for `fltk.sys`. */
  def raw: Ptr[Byte] = handle

  /** Frees it (ending an unfinished `begin()` first). Idempotent. */
  def close(): Unit =
    App.checkThread()
    if cell != null then
      while depth > 0 do { d.Fl_end_offscreen(); depth -= 1 }
      d.Fl_delete_offscreen(!cell)
      stdlib.free(cell.asInstanceOf[Ptr[Byte]])
      cell = null

/** Symbols added with [[Draw.addSymbol]]. `fl_add_symbol` takes a plain C
  * function without user data, so each symbol gets one of a fixed set of C
  * entry points (its slot). FLTK keeps the name pointer: names are copied to
  * C memory once and never freed (re-adding a name reuses its slot).
  */
private[fltk] object Symbols:
  private val drawers = mutable.ArrayBuffer.empty[Color => Unit]
  private val names   = mutable.Map.empty[String, (Int, CString)]

  def fire(slot: Int, c: CUnsignedInt): Unit =
    Callbacks.guard(())(if slot < drawers.size then drawers(slot)(Color(c.toInt)))

  def add(name: String, scalable: Boolean, draw: Color => Unit): Boolean =
    val sc = if scalable then 1 else 0
    names.get(name) match
      case Some((slot, cname)) =>
        drawers(slot) = draw
        d.Fl_add_symbol(cname, entries(slot), sc) != 0
      case None if drawers.size < entries.size =>
        val b     = name.getBytes("UTF-8")
        val cname = stdlib.malloc((b.length + 1).toCSize)
        val _     = string.memcpy(cname, b.at(0), b.length.toCSize)
        cname(b.length) = 0.toByte
        val slot = drawers.size
        drawers += draw
        if d.Fl_add_symbol(cname, entries(slot), sc) != 0 then
          names(name) = (slot, cname)
          true
        else
          drawers.remove(slot)
          stdlib.free(cname)
          false
      case None => false

  // Lambdas passed to CFuncPtr.fromScalaFunction can't capture: one per slot.
  private lazy val entries: IndexedSeq[CFuncPtr1[CUnsignedInt, Unit]] = IndexedSeq(
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(0, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(1, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(2, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(3, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(4, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(5, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(6, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(7, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(8, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(9, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(10, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(11, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(12, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(13, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(14, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(15, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(16, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(17, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(18, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(19, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(20, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(21, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(22, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(23, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(24, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(25, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(26, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(27, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(28, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(29, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(30, c)),
    CFuncPtr1.fromScalaFunction((c: CUnsignedInt) => Symbols.fire(31, c)),
  )
