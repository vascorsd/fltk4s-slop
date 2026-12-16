package fltk

import scala.scalanative.unsafe.*

import fltk.ops.{ImageOps, Raw}
import fltk.sys.Fl_Image

final class ImageClosedException(what: String) extends IllegalStateException(s"$what was already closed")
final class ImageLoadException(what: String) extends RuntimeException(what)

/** An FLTK image (Rust's `ImageExt`). Images aren't widgets: nothing owns
  * them, so an image you create must be closed (`close()`, or `use` with
  * `scala.util.Using`). Giving one to a widget (`widget.image = Some(img)`)
  * hands FLTK a copy, so closing yours afterwards is fine.
  *
  * Images returned by FLTK (`widget.image`, `window.icon`...) are *borrowed*:
  * owned by the widget, valid until it changes or goes; closing them does
  * nothing.
  */
abstract class Image private[fltk] (ptr0: Raw, private[fltk] val ops: ImageOps, val owned: Boolean) extends AutoCloseable:
  App.checkThread()
  private var closed = false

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
  /** Changes the displayed size, keeping the data. */
  final def scale(width: Int, height: Int, proportional: Boolean, canExpand: Boolean): Unit =
    ops.scale(p, width, height, if proportional then 1 else 0, if canExpand then 1 else 0)
  /** Makes it look inactive (greyed out), in place. */
  final def inactive(): Unit = ops.inactive(p)

  /** An owned copy (of the same type). */
  def copy(): Image = Image.wrap(ops.copy(p), owned = true).get
  /** An owned copy with resized pixel data. */
  def copySized(w: Int, h: Int): Image = Image.wrap(ops.copy_sized(p, w, h), owned = true).get

  override def toString: String =
    s"${getClass.getSimpleName}@${java.lang.Long.toHexString(ptr0.toLong)}" + (if closed then " (closed)" else "")

object Image:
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

/** Companion helper for image types; their loaders live in Images.scala. */
abstract class ImageCompanion[I <: Image](private[fltk] val ops: ImageOps, private[fltk] val wrap: (Raw, Boolean) => I):
  /** Takes ownership of an image pointer known to be of this type. */
  def unsafeFromRaw(r: Raw): I = { App.checkThread(); wrap(r, true) }
  /** Wraps a freshly created image, failing (and freeing it) if FLTK couldn't load it. */
  private[fltk] def loaded(r: Raw, what: => String): I =
    if r == null then throw ImageLoadException(s"cannot load $what")
    val img = wrap(r, true)
    if img.failed then { img.close(); throw ImageLoadException(s"cannot load $what") }
    img
