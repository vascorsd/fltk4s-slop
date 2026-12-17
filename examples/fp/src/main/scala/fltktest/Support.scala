// Helpers for the fp versions of the FLTK test/ ports, written for this repo. No copyright
// is claimed; CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import cats.effect.{IO, Resource}
import scala.util.Using

import fltk.effect.*
import harness.Check

private[fltktest] object Support:
  /** A top-level window whose widget tree is built by core code in `build`,
    * exactly as the core version builds it (FLTK's begin/end nesting: a new
    * window or group takes the widgets created after it). `build` returns
    * the window and whatever handles the program needs. The window (with
    * its children) is deleted on release.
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

  /** Waits until the window manager has given `win` the size `w`x`h` (it may
    * report a resize asynchronously). The fp version of core's
    * `ResizeRule.resizeWindow`, which spins a nested event loop instead.
    */
  def resizeWindow(win: Widget[fltk.Widget], w: Int, h: Int): IO[Unit] =
    win.exec(_.setSize(w, h)) >>
      Check.eventually(win.exec(x => (x.w, x.h)).flatMap(s => Check(s == (w, h), s"window is ${s._1}x${s._2}, wanted ${w}x$h")))

  /** Pixel (x, y) of widget `w` drawn offscreen. GUI thread. */
  def pixel(w: fltk.Widget, x: Int, y: Int): (Int, Int, Int) =
    Using.resource(fltk.ImageSurface(w.w, w.h)) { surf =>
      surf.draw(w)
      Using.resource(surf.image()) { img =>
        val px = img.toRgbData
        val i  = (y * img.w + x) * 3
        (px(i) & 0xff, px(i + 1) & 0xff, px(i + 2) & 0xff)
      }
    }

  /** Widget `w` drawn offscreen, as RGB bytes, with its size. GUI thread. */
  def rgb(w: fltk.Widget): (Array[Byte], Int, Int) =
    Using.resource(fltk.ImageSurface(w.w, w.h)) { surf =>
      surf.draw(w)
      Using.resource(surf.image())(img => (img.toRgbData, img.w, img.h))
    }

  /** Example assets, from `examples/upstream/assets` (as core's
    * `harness.Assets`; smoke.sh runs the fp binary from examples/fp).
    */
  object Assets:
    private val dir: java.io.File =
      sys.env.get("FLTK_EXAMPLES_ASSETS").map(java.io.File(_))
        .orElse(List("../upstream/assets", "examples/upstream/assets", "assets").map(java.io.File(_)).find(_.isDirectory))
        .getOrElse(java.io.File("assets"))

    /** Absolute path of `assets/<name>`. */
    def apply(name: String): String = java.io.File(dir, name).getAbsolutePath
