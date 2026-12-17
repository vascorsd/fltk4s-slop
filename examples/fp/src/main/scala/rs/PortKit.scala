// Helpers for the fp versions of the fltk-rs ports, written for this repo. No copyright
// is claimed; CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import cats.effect.{IO, Resource}
import cats.effect.std.Queue
import fs2.Stream
import scala.util.Using

import fltk.effect.*

private[rs] object PortKit:
  /** A top-level window whose widget tree is built by core code in `build`,
    * exactly as the core version builds it (FLTK's begin/end nesting, so
    * `sizeOfParent`, `centerOfParent`... work as in core). `build` returns
    * the window and the widgets the program needs. Deleted (with its
    * children) on release.
    */
  def built[W <: fltk.WindowExt, A](gui: Gui)(build: => (W, A)): Resource[IO, (Widget[W], A)] =
    Resource.make(gui.exec {
      val (w, a) = fltk.Group.unparented(build)
      w.end()
      (gui.wrap(w), a)
    })((w, _) => gui.exec(if !w.core.isDeleted then w.core.delete()))

  /** Absolute path of `examples/upstream/assets/<name>`, found like the core
    * harness's `Assets` (FLTK_EXAMPLES_ASSETS, or relative to the working
    * directory: examples/fp, the repo root or examples/upstream).
    */
  def asset(name: String): String =
    val dir = sys.env.get("FLTK_EXAMPLES_ASSETS").map(java.io.File(_))
      .orElse(List("../upstream/assets", "examples/upstream/assets", "assets").map(java.io.File(_)).find(_.isDirectory))
      .getOrElse(java.io.File("assets"))
    java.io.File(dir, name).getAbsolutePath

  /** Pixel (x, y) of an RGB image's data. */
  def at(px: Array[Byte], w: Int, x: Int, y: Int): (Int, Int, Int) =
    val i = (y * w + x) * 3
    (px(i) & 0xff, px(i + 1) & 0xff, px(i + 2) & 0xff)

  /** Messages sent by code (the self-test, or the program itself), merged
    * with the ones from widgets: the fp version of core code calling an
    * update method directly.
    */
  final class Inbox[A] private (q: Queue[IO, A]):
    def send(a: A): IO[Unit]     = q.offer(a)
    def stream: Stream[IO, A]    = Stream.fromQueueUnterminated(q)

  object Inbox:
    def apply[A]: Resource[IO, Inbox[A]] = Resource.eval(Queue.unbounded[IO, A].map(new Inbox(_)))

  /** Renders `w` offscreen and gives its RGB data with the image's size. GUI thread. */
  def render(w: fltk.Widget): (Array[Byte], Int, Int) =
    Using.resource(fltk.ImageSurface(w.w, w.h)) { surf =>
      surf.draw(w)
      Using.resource(surf.image())(img => (img.toRgbData, img.w, img.h))
    }
