// Helpers for the fp versions of the FLTK test/ ports, written for this repo. No copyright
// is claimed; CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import cats.effect.{FiberIO, IO, Outcome, Resource}
import fs2.concurrent.SignallingRef
import cats.syntax.all.*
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

  /** The fp version of core's `ResizeRule.checkSizes`: checks the layout
    * for the window's current size, then for each of `sizes`.
    */
  def checkSizes(win: Widget[fltk.Widget], n: ResizeRule.Node, sizes: (Int, Int)*): IO[Unit] =
    win.exec(_ => ResizeRule.check(n)) >>
      sizes.toList.traverse_((w, h) => resizeWindow(win, w, h) >> win.exec(_ => ResizeRule.check(n)))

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

  /** A state machine over a stream of messages, for programs whose
    * reactions are effects (a dialog, a cursor change) rather than a view of
    * a model: `step` handles one message at a time and gives the next state.
    * Like [[harness.Mvu]], `after(action)` waits until the message `action`
    * produces has been handled.
    */
  final class Machine[S] private (state: SignallingRef[IO, (S, Long)], fiber: FiberIO[Unit]):
    def get: IO[S] = state.get.map(_._1)
    def failed: IO[Nothing] = fiber.join.flatMap {
      case Outcome.Errored(e) => IO.raiseError(e)
      case _                  => IO.never
    }
    def after(action: IO[Unit]): IO[S] =
      state.get.flatMap((_, n) => action >> IO.race(state.waitUntil(_._2 > n), failed) >> get)

  object Machine:
    def apply[S, M](init: S, messages: fs2.Stream[IO, M])(step: (S, M) => IO[S]): Resource[IO, Machine[S]] =
      for
        state <- Resource.eval(SignallingRef[IO].of((init, 0L)))
        loop   = messages.evalScan(init)((s, m) => step(s, m).flatTap(next => state.update((_, n) => (next, n + 1)))).compile.drain
        fiber <- Resource.make(loop.start)(_.cancel)
      yield new Machine(state, fiber)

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
