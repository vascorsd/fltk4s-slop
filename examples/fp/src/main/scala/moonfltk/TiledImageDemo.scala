// Ported from MoonFLTK `examples/fltk/tiled_image.lua`
//   https://github.com/stetre/moonfltk/blob/8c63723dbbc85e41be97e3a4685ab66e4ea72e7b/examples/fltk/tiled_image.lua
//   Copyright (c) 2016 Stefano Trettel. MIT: examples/upstream/licenses/moonfltk-MIT.txt
// which was itself ported from FLTK `test/tiled_image.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/tiled_image.cxx
//   Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/moonfltk/TiledImageDemo.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package moonfltk

import cats.effect.{Deferred, IO, Resource}
import scala.util.Using

import fltk.effect.*
import fltk.{ImageSurface, TiledImage, XpmImage}
import harness.Check

/** moonfltk examples/fltk/tiled_image.lua (MIT, (c) 2016 Stefano Trettel;
  * derived from FLTK's test/tiled_image.cxx): a group's background image
  * tiled from an XPM, and a Close button (its click stream hides the window
  * and ends the program). (Named TiledImageDemo: `TiledImage` is the fltk
  * type.)
  */
object TiledImageDemo extends harness.FpExample:
  def name    = "moonfltk/tiled_image_demo"
  def mirrors = Some("examples/upstream/src/main/scala/moonfltk/TiledImageDemo.scala")

  final case class Ui(window: Widget[fltk.DoubleWindow], group: Widget[fltk.Group], b: Button, closed: Deferred[IO, Unit], logic: IO[Nothing])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      window <- gui.window(fltk.DoubleWindow(400, 400, ""))
      group  <- window.child {
                  val g = fltk.Group(0, 0, 400, 400)
                  Using.resource(XpmImage.load(harness.Assets("porsche.xpm"))) { xpm =>
                    Using.resource(TiledImage(xpm))(t => g.image = Some(t)) // the group keeps a copy
                  }
                  g.align = Align.Inside
                  g
                }
      b      <- group.button(340, 365, 50, 25, "Close")
      _      <- Resource.eval(window.exec(_.resizable(group.core)) >> window.show)
      clicks <- b.subscribeCallbacks(_ => ())
      closed <- Resource.eval(Deferred[IO, Unit])
      logic  <- harness.Logic(clicks.head.evalMap(_ => window.hide >> closed.complete(())).compile.drain)
    yield Ui(window, group, b, closed, logic)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(IO.race(ui.window.closeRequested, ui.closed.get), ui.logic).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      _ <- group.exec { group =>
             assert(group.image.exists(_.isInstanceOf[TiledImage]), s"group image is ${group.image}")
             // the porsche tile (64x64) repeats: pixel (5, 5) equals pixel (69, 69)
             Using.resource(ImageSurface(400, 400)) { surf =>
               surf.draw(group)
               Using.resource(surf.image()) { img =>
                 val px = img.toRgbData
                 def at(x: Int, y: Int) = { val i = (y * 400 + x) * 3; (px(i), px(i + 1), px(i + 2)) }
                 val pts = Seq((5, 5), (30, 20), (50, 40))
                 assert(pts.forall((x, y) => at(x, y) == at(x + 64, y + 64)), "not tiled every 64 px")
                 assert(pts.map(at.tupled).distinct.size > 1, "flat colour: no image drawn")
               }
             }
           }
      _ <- b.click >> closed.get
      s <- window.exec(_.shown)
      _ <- Check(!s, "Close didn't hide the window")
    yield ()
