package fltk

import scala.scalanative.unsafe.*

import fltk.ops.Raw
import fltk.sys.{surface as s, *}

/** Something FLTK can draw to (Rust's `SurfaceDevice`): the screen, an
  * [[ImageSurface]], an [[SvgFileSurface]] or a printer. `Draw` functions
  * go to the current surface; make one current with [[SurfaceDevice.pushCurrent]]
  * (or `surface.drawing { ... }`) and restore the previous with `popCurrent`.
  */
trait SurfaceDevice extends AutoCloseable:
  /** The `Fl_Surface_Device*`, for `fltk.sys`. */
  def devicePtr: Ptr[Fl_Surface_Device]
  def isCurrent: Boolean = s.Fl_Surface_Device_is_current(devicePtr) != 0
  private[fltk] var pushes = 0

  /** Runs `body` with this as the drawing target. */
  final def drawing[A](body: => A): A =
    SurfaceDevice.pushCurrent(this)
    try body finally SurfaceDevice.popCurrent()

  /** Pops it if it's still current (an unbalanced push), so FLTK never draws to a deleted surface. */
  protected final def releaseCurrent(): Unit =
    while pushes > 0 && isCurrent do SurfaceDevice.popCurrent()

object SurfaceDevice:
  private var stack: List[SurfaceDevice] = Nil
  private[fltk] def depth: Int = stack.length
  /** Pops the drawing targets pushed since the depth was `n`. */
  private[fltk] def unwindTo(n: Int): Unit = while stack.length > n do popCurrent()

  /** Makes `d` the drawing target until the matching [[popCurrent]]. */
  def pushCurrent(d: SurfaceDevice): Unit =
    App.checkThread()
    s.Fl_Surface_Device_push_current(d.devicePtr)
    d.pushes += 1
    stack ::= d
  /** Restores the drawing target that was current before the last [[pushCurrent]]. */
  def popCurrent(): Unit =
    App.checkThread()
    stack match
      case d :: rest =>
        // (cfltk's Fl_Surface_Device_pop_current always returns NULL, so the
        // popped surface is tracked here.)
        val _ = s.Fl_Surface_Device_pop_current()
        d.pushes -= 1
        stack = rest
      case Nil => throw IllegalStateException("SurfaceDevice.popCurrent() without pushCurrent()")

/** Draws into an image instead of the screen (FLTK's `Fl_Image_Surface`).
  * Coordinates start at (0, 0). `highRes`: use the screen's pixel density
  * (more pixels than units on HiDPI screens), see [[highresImage]].
  * {{{
  * Using.resource(ImageSurface(100, 100)) { surf =>
  *   surf.drawing { Draw.rectfWithColor(0, 0, 100, 100, Color.White); surf.draw(button, 0, 0) }
  *   surf.image() // an RgbImage to keep
  * }
  * }}}
  */
final class ImageSurface(val width: Int, val height: Int, highRes: Boolean = false) extends SurfaceDevice:
  App.checkThread()
  require(width > 0 && height > 0, s"bad size ${width}x$height")
  private var p0: Ptr[Fl_Image_Surface] = s.Fl_Image_Surface_new(width, height, if highRes then 1 else 0)
  if p0 == null then throw IllegalStateException(s"cannot create a ${width}x$height image surface")

  def isClosed: Boolean = p0 == null
  private def p: Ptr[Fl_Image_Surface] =
    App.checkThread()
    if p0 == null then throw IllegalStateException("ImageSurface was already closed")
    p0
  def raw: Ptr[Fl_Image_Surface]             = p
  def devicePtr: Ptr[Fl_Surface_Device]      = p.asInstanceOf[Ptr[Fl_Surface_Device]]

  /** A copy of everything drawn so far: an owned RGB image of `width x height`
    * units (FLTK's `image()`; can be called while current or not).
    */
  def image(): RgbImage =
    val r = s.Fl_Image_Surface_image(p)
    RgbImage.loaded(r.asInstanceOf[Raw], "image surface content")
  /** Like [[image]], at full resolution: an owned shared image, scaled to
    * `width x height` units (create the surface with `highRes = true`).
    */
  def highresImage(): SharedImage =
    val r = s.Fl_Image_Surface_highres_image(p)
    SharedImage.loaded(r.asInstanceOf[Raw], "image surface content")
  /** Where drawing coordinates (0, 0) end up. */
  def origin: (Int, Int) =
    val q = p
    Zone { val a = alloc[CInt](2); s.Fl_Image_Surface_origin(q, a, a + 1); (a(0), a(1)) }
  def setOrigin(x: Int, y: Int): Unit = s.Fl_Image_Surface_set_origin(p, x, y)
  /** Adapts it to a changed GUI scale, keeping its content. */
  def rescale(): Unit = s.Fl_Image_Surface_rescale(p)
  /** Draws `widget` (and its children) with its top-left at (dx, dy). Needn't
    * be current: FLTK makes it current for the call.
    */
  def draw(widget: Widget, dx: Int = 0, dy: Int = 0): Unit =
    s.Fl_Image_Surface_draw(p, widget.raw.asInstanceOf[Ptr[Byte]], dx, dy)
  /** Draws a shown window with its title bar and border. */
  def drawDecoratedWindow(win: WindowExt, dx: Int = 0, dy: Int = 0): Unit =
    s.Fl_Image_Surface_draw_decorated_window(p, win.raw.asInstanceOf[Ptr[Byte]], dx, dy)

  /** Frees it (popping it first if it's still the drawing target). Idempotent. */
  def close(): Unit =
    App.checkThread()
    if p0 != null then
      releaseCurrent()
      s.Fl_Image_Surface_delete(p0)
      p0 = null

/** Draws into an SVG file (FLTK's `Fl_SVG_File_Surface`). The file is
  * complete once the surface is closed.
  */
final class SvgFileSurface(val width: Int, val height: Int, val path: String) extends SurfaceDevice:
  App.checkThread()
  require(width > 0 && height > 0, s"bad size ${width}x$height")
  // cfltk fopen()s the path and hands FLTK the FILE* unchecked: check first.
  locally {
    val f = java.io.File(path)
    try java.io.FileOutputStream(f).close()
    catch case e: java.io.IOException => throw java.io.IOException(s"cannot write $path: ${e.getMessage}", e)
  }
  private var p0: Ptr[Fl_SVG_File_Surface] = Zone(s.Fl_SVG_File_Surface_new(width, height, toCString(path)))
  if p0 == null then throw IllegalStateException(s"cannot create SVG surface $path")

  def isClosed: Boolean = p0 == null
  private def p: Ptr[Fl_SVG_File_Surface] =
    App.checkThread()
    if p0 == null then throw IllegalStateException("SvgFileSurface was already closed")
    p0
  def raw: Ptr[Fl_SVG_File_Surface]        = p
  def devicePtr: Ptr[Fl_Surface_Device]   = p.asInstanceOf[Ptr[Fl_Surface_Device]]

  def setOrigin(x: Int, y: Int): Unit = s.Fl_SVG_File_Surface_origin(p, x, y)
  /** (width, height) available for drawing. */
  def printableRect: (Int, Int) =
    val q = p
    Zone { val a = alloc[CInt](2); val _ = s.Fl_SVG_File_Surface_printable_rect(q, a, a + 1); (a(0), a(1)) }
  def draw(widget: Widget, dx: Int = 0, dy: Int = 0): Unit =
    s.Fl_SVG_File_Surface_draw(p, widget.raw.asInstanceOf[Ptr[Byte]], dx, dy)
  def drawDecoratedWindow(win: WindowExt, dx: Int = 0, dy: Int = 0): Unit =
    s.Fl_SVG_File_Surface_draw_decorated_window(p, win.raw.asInstanceOf[Ptr[Byte]], dx, dy)

  /** Finishes and closes the file. Idempotent. */
  def close(): Unit =
    App.checkThread()
    if p0 != null then
      releaseCurrent()
      s.Fl_SVG_File_Surface_delete(p0)
      p0 = null
