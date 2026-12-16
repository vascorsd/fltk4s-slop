package fltk

import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.sys.{draw => d}

/** FLTK's drawing functions (`fl_draw.H`, Rust's `fltk::draw`).
  *
  * Only valid while FLTK is drawing: inside a `draw` hook (`widget.draw(w =>
  * ...)`), or between `begin`/`end` of an offscreen or image surface. Outside
  * of those there's no graphics context and FLTK may crash. Coordinates are
  * window-relative (a widget's own area is `w.x, w.y, w.w, w.h`).
  */
object Draw:
  // ------------------------------------------------------------- color ----
  def setDrawColor(c: Color): Unit                 = d.Fl_set_color_int(c.code.toUInt)
  def setDrawRgbColor(r: Int, g: Int, b: Int): Unit = d.Fl_set_color_rgb(r.toUByte, g.toUByte, b.toUByte)
  def drawColor: Color                             = Color(d.Fl_get_color().toInt)

  // -------------------------------------------------------------- clip ----
  def pushClip(x: Int, y: Int, w: Int, h: Int): Unit = d.Fl_push_clip(x, y, w, h)
  def pushNoClip(): Unit                             = d.Fl_push_no_clip()
  def popClip(): Unit                                = d.Fl_pop_clip()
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
  def pushMatrix(): Unit                        = d.Fl_push_matrix()
  def popMatrix(): Unit                         = d.Fl_pop_matrix()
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
  def setFont(f: Font, size: Int): Unit = d.Fl_set_draw_font(f.code, size)
  def font: Font                        = Font(d.Fl_font())
  def size: Int                         = d.Fl_size()
  /** Recommended line spacing for the current font. */
  def height: Int                       = d.Fl_height()
  def descent: Int                      = d.Fl_descent()
  def width(s: String): Double          = Zone(d.Fl_width(toCString(s)))
  def charWidth(c: Int): Double         = d.Fl_width3(c.toUInt)
  /** Exact ink box of the text: (dx, dy, w, h) relative to the drawing origin. */
  def textExtents(s: String): (Int, Int, Int, Int) =
    val a = stackalloc[CInt](4)
    Zone(d.Fl_text_extents(toCString(s), a, a + 1, a + 2, a + 3))
    (a(0), a(1), a(2), a(3))
  /** Size of the text as `drawText` would lay it out, wrapping at `wrapWidth` (0 = no wrap). */
  def measure(s: String, wrapWidth: Int = 0, drawSymbols: Boolean = true): (Int, Int) =
    val a = stackalloc[CInt](2)
    a(0) = wrapWidth; a(1) = 0
    Zone(d.Fl_measure(toCString(s), a, a + 1, if drawSymbols then 1 else 0))
    (a(0), a(1))
  /** Text with its baseline starting at (x, y). */
  def drawText(s: String, x: Int, y: Int): Unit = Zone(d.Fl_draw(toCString(s), x, y))
  /** Rotated text (degrees counter-clockwise). */
  def drawTextAngled(angle: Int, s: String, x: Int, y: Int): Unit = Zone(d.Fl_draw2(angle, toCString(s), x, y))
  /** Text aligned inside a box, with `@` symbols and line breaks (like labels). */
  def drawTextBox(s: String, x: Int, y: Int, w: Int, h: Int, align: Align, drawSymbols: Boolean = true): Unit =
    // cfltk reads the image through `img` (`*img`): pass a pointer to a null image.
    Zone(d.Fl_draw5(toCString(s), x, y, w, h, align.code, alloc[Ptr[Byte]](1), if drawSymbols then 1 else 0))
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
