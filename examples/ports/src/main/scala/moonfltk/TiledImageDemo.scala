// Ported from MoonFLTK `examples/fltk/tiled_image.lua`
//   https://github.com/stetre/moonfltk/blob/8c63723dbbc85e41be97e3a4685ab66e4ea72e7b/examples/fltk/tiled_image.lua
//   Copyright (c) 2016 Stefano Trettel. MIT: examples/ports/licenses/moonfltk-MIT.txt
// which was itself ported from FLTK `test/tiled_image.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/tiled_image.cxx
//   Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package moonfltk

import scala.util.Using

import fltk.*

/** moonfltk examples/fltk/tiled_image.lua (MIT, (c) 2016 Stefano Trettel;
  * derived from FLTK's test/tiled_image.cxx): a group's background image
  * tiled from an XPM. (Named TiledImageDemo: `TiledImage` is the fltk type.)
  */
object TiledImageDemo:
  def main(args: Array[String]): Unit =
    val window = DoubleWindow(400, 400, "")
    val group  = Group(0, 0, 400, 400)
    Using.resource(XpmImage.load("assets/porsche.xpm")) { xpm =>
      Using.resource(TiledImage(xpm))(t => group.image = Some(t)) // the group keeps a copy
    }
    group.align = Align.Inside

    val b = Button(340, 365, 50, 25, "Close")
    b.setCallback(_ => window.hide())

    group.end()
    window.resizable(group)
    window.end()
    window.show()
    App.run()
