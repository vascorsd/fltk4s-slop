// Ported from FLTK `test/overlay.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/overlay.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest


import fltk.*

/** FLTK test/overlay.cxx: an Fl_Overlay_Window drawing a red rectangle in
  * its overlay plane, and four buttons (shortcuts a to d) that make it
  * wider, narrower, taller or shorter. (The original's command-line option
  * to pick the overlay colour is left out.)
  */
object Overlay:
  def main(args: Array[String]): Unit =
    var width  = 10
    var height = 10

    val ovl = OverlayWindow(400, 400, "")
    ovl.drawOverlay {
      Draw.setDrawColor(Color.Red)
      Draw.rect((ovl.w - width) / 2, (ovl.h - height) / 2, width, height)
    }
    def button(x: Int, y: Int, label: String, key: Char)(cb: => Unit): Unit =
      val b = Button(x, y, 100, 100, label)
      b.setCallback(_ => cb)
      b.shortcut = Shortcut(key.toInt)
    button(50, 50, "wider\n(a)", 'a') { width += 20; ovl.redrawOverlay() }
    button(250, 50, "narrower\n(b)", 'b') { width -= 20; ovl.redrawOverlay() }
    button(50, 250, "taller\n(c)", 'c') { height += 20; ovl.redrawOverlay() }
    button(250, 250, "shorter\n(d)", 'd') { height -= 20; ovl.redrawOverlay() }
    ovl.makeResizable(true)
    ovl.end()
    ovl.show()
    ovl.redrawOverlay()
    App.run()
