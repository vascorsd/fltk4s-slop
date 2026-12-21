// Helpers shared by the fp examples, written for this repo. No copyright is claimed;
// CC0-1.0 (LICENSE). See NOTICE.md.

package harness

import cats.effect.{IO, Resource}

import fltk.effect.*

/** What several fp ports need: a window built by core code, and offscreen
  * rendering for pixel checks. (`fltktest.Support` and `rs.PortKit` re-export
  * these under the names their ports use.)
  */
object Kit:
  /** A top-level window whose widget tree is built by core code in `build`,
    * exactly as the core version builds it (FLTK's begin/end nesting: a new
    * window or group takes the widgets created after it, so `sizeOfParent`,
    * `centerOfParent`... work as in core). `build` returns the window and the
    * widgets the program needs. The window (with its children) is deleted on
    * release.
    */
  def built[W <: fltk.WindowExt, A](gui: Gui)(build: => (W, A)): Resource[IO, (Widget[W], A)] =
    Resource.make(gui.exec {
      val (w, a) = fltk.Group.unparented(build)
      w.end()
      (gui.wrap(w), a)
    })((w, _) => gui.exec(if !w.core.isDeleted then w.core.delete()))

  /** [[built]] when the program needs only the window. */
  def window[W <: fltk.WindowExt](gui: Gui)(build: => W): Resource[IO, Widget[W]] =
    built(gui)((build, ())).map(_._1)

  /** Widget `w` drawn offscreen, as RGB bytes, with the image's size. GUI
    * thread. The test kit's `Pixels.render`, as a tuple.
    */
  def render(w: fltk.Widget): (Array[Byte], Int, Int) =
    val r = fltk.effect.testkit.Pixels.render(w)
    (r.rgb, r.w, r.h)

  /** Pixel (x, y) of RGB data `px` of an image `w` pixels wide. */
  def at(px: Array[Byte], w: Int, x: Int, y: Int): (Int, Int, Int) =
    val i = (y * w + x) * 3
    (px(i) & 0xff, px(i + 1) & 0xff, px(i + 2) & 0xff)

  /** Pixel (x, y) of widget `w` drawn offscreen. GUI thread. */
  def pixel(w: fltk.Widget, x: Int, y: Int): (Int, Int, Int) =
    fltk.effect.testkit.Pixels.render(w).at(x, y)
