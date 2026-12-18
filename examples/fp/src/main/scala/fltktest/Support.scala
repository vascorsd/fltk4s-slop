// Helpers for the fp versions of the FLTK test/ ports, written for this repo. No copyright
// is claimed; CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import cats.effect.{IO, Resource}
import cats.syntax.all.*

import fltk.effect.*
import harness.Check

private[fltktest] object Support:
  // Shared with the other fp ports (harness.Kit); `rgb` is Kit's `render`.
  export harness.Kit.{built, window, pixel, render as rgb}

  /** Waits until the window manager has given `win` the size `w`x`h` (it may
    * report a resize asynchronously). The fp version of core's
    * `ResizeRule.resizeWindow`, which spins a nested event loop instead.
    */
  def resizeWindow(win: Widget[fltk.Widget], w: Int, h: Int): IO[Unit] =
    win.exec(_.setSize(w, h)) >>
      Check.eventually(win.exec(x => (x.w, x.h)).flatMap(s => Check(s == (w, h), s"window is ${s._1}x${s._2}, wanted ${w}x$h")))

  /** The fp version of core's `ResizeRule.checkSizes`: checks the layout
    * for the window's current size, then for each of `sizes`.
    */
  def checkSizes(win: Widget[fltk.Widget], n: ResizeRule.Node, sizes: (Int, Int)*): IO[Unit] =
    win.exec(_ => ResizeRule.check(n)) >>
      sizes.toList.traverse_((w, h) => resizeWindow(win, w, h) >> win.exec(_ => ResizeRule.check(n)))

  /** The label alignment toggles of bitmap.cxx, image.cxx and pixmap.cxx,
    * in their order: left, right, top, bottom, inside, text over, inactive.
    */
  final case class AlignToggles(buttons: Seq[Widget[fltk.ToggleButton]]):
    val Seq(leftb, rightb, topb, bottomb, insideb, overb, inactb) = buttons: @unchecked

    /** The alignment and "inactive" they select (core's button_cb). GUI thread. */
    def selected: (Align, Boolean) =
      var i = Align.Center
      if leftb.core.value then i = i | Align.Left
      if rightb.core.value then i = i | Align.Right
      if topb.core.value then i = i | Align.Top
      if bottomb.core.value then i = i | Align.Bottom
      if insideb.core.value then i = i | Align.Inside
      if overb.core.value then i = i | Align.TextOverImage
      (i, inactb.core.value)

    /** What they select, at every click of any of them. */
    def selections: Resource[IO, fs2.Stream[IO, (Align, Boolean)]] =
      buttons.toList.traverse(_.subscribeCallbacks(_ => selected)).map(_.reduce(_ merge _))

    /** Clicks one as the user would (flips it, runs its callback). */
    def click(t: Widget[fltk.ToggleButton]): IO[Unit] = t.exec { t => t.value = !t.value; t.doCallback() }
    def set(t: Widget[fltk.ToggleButton], on: Boolean): IO[Unit] = t.exec { t => t.value = on; t.doCallback() }

  object AlignToggles:
    def apply[G <: fltk.GroupExt](w: Widget[G]): Resource[IO, AlignToggles] =
      List((25, 50, 50, "left"), (75, 50, 50, "right"), (125, 50, 50, "top"), (175, 50, 50, "bottom"),
           (225, 50, 50, "inside"), (25, 75, 100, "text over"), (125, 75, 100, "inactive"))
        .traverse((x, y, ww, l) => w.child(fltk.ToggleButton(x, y, ww, 25, l)))
        .map(new AlignToggles(_))

  /** Example assets, from `examples/upstream/assets`. */
  val Assets: harness.Assets.type = harness.Assets
