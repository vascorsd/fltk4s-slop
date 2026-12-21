package fltk

import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.ops.{ImageOps, Raw}
import fltk.sys.{Fl_Image, Fl_Pixmap, fl, image as sysImage}

final class ImageClosedException(what: String) extends IllegalStateException(s"$what was already closed")
final class ImageLoadException(what: String) extends RuntimeException(what)

/** An FLTK image (Rust's `ImageExt`). Images aren't widgets: nothing owns
  * them, so an image you create must be closed (`close()`, or `use` with
  * `scala.util.Using`). Giving one to a widget (`widget.image = Some(img)`)
  * hands FLTK a copy, so closing yours afterwards is fine.
  *
  * Images returned by FLTK (`widget.image`, `widget.deimage`...) are *borrowed*:
  * owned by the widget, valid until it changes or goes; closing them does
  * nothing. Getters documented as returning a copy (`window.shape`,
  * `browser.icon`, `tree.userIcon`) give you an image to close.
  */
abstract class Image private[fltk] (ptr0: Raw, private[fltk] val ops: ImageOps, val owned: Boolean) extends AutoCloseable:
  App.checkThread()
  private var closed = false
  /** Run (newest first) by `close()` just before an owned image is freed. */
  private[fltk] var closeHooks: List[() => Unit] = Nil

  final def isClosed: Boolean = closed
  private[fltk] final def check(): Unit =
    App.checkThread()
    if closed then throw ImageClosedException(toString)
  protected final def p: Raw = { check(); ptr0 }
  final def raw: Raw = p
  final def imagePtr: Ptr[Fl_Image] = p.asInstanceOf[Ptr[Fl_Image]]

  /** Frees the C++ image (if we own it). Idempotent. */
  final def close(): Unit =
    App.checkThread()
    if !closed then
      if owned then
        val hs = closeHooks
        closeHooks = Nil
        hs.foreach(_())
      closed = true
      if owned then ops.delete(ptr0)

  /** Displayed size (after `scale`). */
  final def width: Int  = ops.width(p)
  final def height: Int = ops.height(p)
  final def w: Int = width
  final def h: Int = height
  /** Size of the pixel data. */
  final def dataW: Int = ops.data_w(p)
  final def dataH: Int = ops.data_h(p)
  /** Bytes per pixel (depth). */
  final def depth: Int = ops.d(p)
  /** Bytes per line of pixel data (0 = width * depth). */
  final def lineData: Int = ops.ld(p)
  final def count: Int = ops.count(p)
  /** True if loading failed (bad file/data). */
  final def failed: Boolean = ops.fail(p) != 0

  /** Draws it at (x, y), clipped to w x h. Only inside a `draw` hook or after `makeCurrent`. */
  final def draw(x: Int, y: Int, w: Int, h: Int): Unit = ops.draw(p, x, y, w, h)
  /** Draws the part starting at (cx, cy) of the image. */
  final def drawExt(x: Int, y: Int, w: Int, h: Int, cx: Int, cy: Int): Unit = ops.draw_ext(p, x, y, w, h, cx, cy)
  /** Changes the displayed size, keeping the data (sizes below 1 count as 1).
    * `proportional` keeps the aspect ratio; `canExpand` allows growing past
    * the data size.
    *
    * Copying a scaled image (which `widget.image = ...` does) resamples it to
    * the displayed size, losing HiDPI detail: to show a large image smaller,
    * set it first and scale the widget's copy (`widget.image.foreach(_.scale(...))`).
    */
  final def scale(width: Int, height: Int, proportional: Boolean, canExpand: Boolean): Unit =
    ops.scale(p, math.max(1, width), math.max(1, height), if proportional then 1 else 0, if canExpand then 1 else 0)
  /** Makes it look inactive (greyed out), in place. */
  final def inactive(): Unit = ops.inactive(p)
  /** Blends every pixel with `c`: `weight` 1 keeps the image, 0 gives plain `c`. In place. */
  final def colorAverage(c: Color, weight: Float): Unit =
    sysImage.Fl_Image_color_average(imagePtr, c.code.toUInt, weight)
  /** Converts it to grayscale, in place. */
  final def desaturate(): Unit = sysImage.Fl_Image_desaturate(imagePtr)
  /** Drops FLTK's cached screen copy (texture), e.g. after changing the pixels
    * of an [[RgbImage]] made from a [[PixelBuffer]].
    */
  final def uncache(): Unit = sysImage.Fl_Image_uncache(imagePtr)

  /** A copy of the pixel data: `dataW * dataH * depth` bytes, rows top to
    * bottom, no padding (depth 1 gray, 2 gray+alpha, 3 RGB, 4 RGBA).
    *
    * Works for RGB-type images (PNG, JPEG, BMP, SVG, ...; an SVG is rasterized
    * first) and pixmaps (GIF, XPM: converted to RGBA). Bitmaps (XBM) have no
    * such data: UnsupportedOperationException.
    */
  final def toRgbData: Array[Byte] =
    if isPixmapType then Image.withPixmapRgb(this)(_.toRgbData)
    else
      val q = p
      this match
        case s: SvgImage => sysImage.Fl_SVG_Image_normalize(q.asInstanceOf[Ptr[fltk.sys.Fl_SVG_Image]])
        case _           => ()
      val (dw, dh, dd) = (ops.data_w(q), ops.data_h(q), ops.d(q))
      val lines        = ops.data(q)
      if ops.count(q) != 1 || dd < 1 || dd > 4 || lines == null || lines(0) == null then
        throw UnsupportedOperationException(s"$this has no RGB pixel data (depth $dd, count ${ops.count(q)})")
      val row    = dw * dd
      val ld     = ops.ld(q)
      val stride = if ld == 0 then row else ld // negative: rows go upwards in memory
      val out    = new Array[Byte](row * dh)
      if row > 0 then
        val base = lines(0).asInstanceOf[Ptr[Byte]]
        for r <- 0 until dh do
          val _ = scala.scalanative.libc.string.memcpy(out.at(r * row), base + r.toLong * stride, row.toCSize)
      out

  /** An owned [[RgbImage]] with the same pixels and displayed size (Rust's
    * `to_rgb`). See [[toRgbData]] for which images have pixels.
    */
  final def toRgb: RgbImage =
    if isPixmapType then
      val q = p
      RgbImage.loaded(sysImage.Fl_RGB_Image_from_pixmap(q.asInstanceOf[Ptr[Fl_Pixmap]]).asInstanceOf[Raw], s"RGB copy of $this")
    else
      val q    = p
      val data = toRgbData
      val img  = RgbImage(data, ops.data_w(q), ops.data_h(q), ColorDepth.fromCode(ops.d(q)))
      img.scale(ops.width(q), ops.height(q), proportional = false, canExpand = true)
      img

  /** Fl_Pixmap and its subclasses (XPM, GIF): data is XPM text, not pixels. */
  private def isPixmapType: Boolean = fltk.ops.Fl_Pixmap.from_dyn_ptr(imagePtr) != null

  /** An owned copy (of the same type). */
  def copy(): Image = Image.wrap(ops.copy(p), owned = true).get
  /** An owned copy with resized pixel data. */
  def copySized(w: Int, h: Int): Image = Image.wrap(ops.copy_sized(p, w, h), owned = true).get

  override def toString: String =
    s"${getClass.getSimpleName}@${java.lang.Long.toHexString(ptr0.toLong)}" + (if closed then " (closed)" else "")

object Image:
  /** Calls `f` with a pointer cfltk may `copy()` and later `delete`. For a
    * `SharedImage` `copy()` is the pooled object itself, and deleting it
    * leaves the pool pointing at freed memory (FINDINGS 3.15), so a shared
    * image is passed as an RGB copy (closed after: cfltk keeps its own copy).
    */
  private[fltk] def unshared[A](img: Option[Image])(f: Ptr[Byte] => A): A = img match
    case Some(s: SharedImage) =>
      val rgb = s.toRgb
      try f(rgb.raw.asInstanceOf[Ptr[Byte]]) finally rgb.close()
    case Some(i) => f(i.raw.asInstanceOf[Ptr[Byte]])
    case None    => f(null)

  /** Wraps an image pointer by its real C++ class; None for null. */
  private[fltk] def wrap(r: Raw | Ptr[Byte], owned: Boolean): Option[Image] =
    val q = r.asInstanceOf[Raw]
    if q == null then None
    else
      val t = fltk.ops.imageTypes.find(_.from_dyn_ptr(q.asInstanceOf[Ptr[Fl_Image]]) != null).getOrElse(fltk.ops.Fl_Image)
      Some(imageClasses(t.cName)(q, owned))

  /** An image FLTK owns (a widget's image, a window's icon...). */
  private[fltk] def borrowed(r: Ptr[Byte]): Option[Image] = wrap(r, owned = false)

  /** Takes ownership of an image pointer from `fltk.sys` (it will be freed on close). */
  def unsafeFromRaw(r: Raw): Option[Image] = { App.checkThread(); wrap(r, owned = true) }

  /** How images are resized when drawn at another size (FLTK's `Fl_Image::scaling_algorithm`). */
  def scalingAlgorithm: RgbScaling = { App.checkThread(); RgbScaling(sysImage.Fl_Image_scaling_algorithm()) }
  def scalingAlgorithm_=(a: RgbScaling): Unit = setScalingAlgorithm(a)
  def setScalingAlgorithm(a: RgbScaling): Unit = { App.checkThread(); sysImage.Fl_Image_set_scaling_algorithm(a.code) }

  /** Registers FLTK's image file formats with [[SharedImage]] (and the file
    * chooser's preview). [[App.init]] already does it, so this only makes
    * sure FLTK is initialised. Idempotent.
    */
  def registerImages(): Unit = { App.checkThread(); sysImage.Fl_register_images() }
  /** Sets up the file type icons of FLTK's own file chooser and file browser
    * (`Fl_File_Icon::load_system_icons`, src/Fl_File_Icon2.cxx:571-760, through
    * cfltk's `Fl_load_system_icons`): the desktop's, from KDE's `mimelnk`
    * directory or a few older Unix icon directories, when they exist;
    * otherwise FLTK's own drawn icons. Once only. fltk-rs calls it with
    * `register_images`.
    */
  def loadSystemIcons(): Unit = { App.checkThread(); fl.Fl_load_system_icons() }

  private[fltk] def withPixmapRgb[A](img: Image)(f: RgbImage => A): A =
    val rgb = img.toRgb
    try f(rgb) finally rgb.close()

/** Bytes per pixel of raw image data (Rust's `ColorDepth`). */
enum ColorDepth(val code: Int):
  case L8    extends ColorDepth(1) // gray
  case La8   extends ColorDepth(2) // gray + alpha
  case Rgb8  extends ColorDepth(3)
  case Rgba8 extends ColorDepth(4)

object ColorDepth:
  def fromCode(d: Int): ColorDepth =
    ColorDepth.values.find(_.code == d).getOrElse(throw IllegalArgumentException(s"no color depth $d (1 to 4)"))

/** Companion helper for image types; their loaders live in ImageTypes.scala. */
abstract class ImageCompanion[I <: Image](private[fltk] val ops: ImageOps, private[fltk] val wrap: (Raw, Boolean) => I):
  /** Takes ownership of an image pointer known to be of this type. */
  def unsafeFromRaw(r: Raw): I = { App.checkThread(); wrap(r, true) }
  /** Wraps a freshly created image, failing (and freeing it) if FLTK couldn't load it. */
  private[fltk] def loaded(r: Raw, what: => String): I =
    if r == null then throw ImageLoadException(s"cannot load $what")
    val img = wrap(r, true)
    if img.failed then { img.close(); throw ImageLoadException(s"cannot load $what") }
    img
