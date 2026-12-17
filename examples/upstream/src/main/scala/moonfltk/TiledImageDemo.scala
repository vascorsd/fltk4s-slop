// Ported from MoonFLTK `examples/fltk/tiled_image.lua`
//   https://github.com/stetre/moonfltk/blob/8c63723dbbc85e41be97e3a4685ab66e4ea72e7b/examples/fltk/tiled_image.lua
//   Copyright (c) 2016 Stefano Trettel. MIT: examples/upstream/licenses/moonfltk-MIT.txt
// which was itself ported from FLTK `test/tiled_image.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/tiled_image.cxx
//   Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package moonfltk

import scala.util.Using

import fltk.*

/** moonfltk examples/fltk/tiled_image.lua (MIT, (c) 2016 Stefano Trettel;
  * derived from FLTK's test/tiled_image.cxx): a group's background image
  * tiled from an XPM. (Named TiledImageDemo: `TiledImage` is the fltk type.)
  */
object TiledImageDemo extends harness.Example:
  def source = harness.Source.moonFltk("examples/fltk/tiled_image.lua", harness.Source.fltk("test/tiled_image.cxx"))

  private var group: Group  = null
  private var b: Button     = null
  private var window: DoubleWindow = null

  def run(): Unit =
    window = DoubleWindow(400, 400, "")
    group = Group(0, 0, 400, 400)
    Using.resource(XpmImage.load(harness.Assets("porsche.xpm"))) { xpm =>
      Using.resource(TiledImage(xpm))(t => group.image = Some(t)) // the group keeps a copy
    }
    group.align = Align.Inside

    b = Button(340, 365, 50, 25, "Close")
    b.setCallback(_ => window.hide())

    group.end()
    window.resizable(group)
    window.end()
    window.show()
    App.run()

  override def selfTest(): Unit =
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
    b.doCallback()
    assert(!window.shown, "Close didn't hide the window")
