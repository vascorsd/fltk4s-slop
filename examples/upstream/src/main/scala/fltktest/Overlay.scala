// Ported from FLTK `test/overlay.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/overlay.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import scala.scalanative.unsafe.*
import scala.util.control.NonFatal

import fltk.*
import fltk.sys.{custom_draw_callback, Fl_Overlay_Window, Fl_Widget}

/** FLTK test/overlay.cxx: an Fl_Overlay_Window drawing a red rectangle in
  * its overlay plane, and four buttons (shortcuts a to d) that make it
  * wider, narrower, taller or shorter. (The original's command-line option
  * to pick the overlay colour is left out.)
  */
object Overlay extends harness.Example:
  def source = harness.Source.fltk("test/overlay.cxx")

  var width  = 10
  var height = 10

  var ovl: OverlayWindow = null
  var buttons: Seq[Button] = Nil
  /** What the last draw_overlay() drew, and how many times it ran. */
  var drawn: (Int, Int, Int, Int) = null
  var draws = 0

  def drawOverlay(): Unit =
    Draw.setDrawColor(Color.Red)
    drawn = ((ovl.w - width) / 2, (ovl.h - height) / 2, width, height)
    Draw.rect(drawn._1, drawn._2, drawn._3, drawn._4)
    draws += 1

  // fltk-core has no overlay hook: install cfltk's draw_overlay callback
  // directly. Exceptions must not cross into C.
  private val drawOverlayCb: custom_draw_callback = CFuncPtr2.fromScalaFunction { (_: Ptr[Fl_Widget], _: Ptr[Byte]) =>
    try Overlay.drawOverlay()
    catch case NonFatal(e) => { App.errorCount += 1; App.onError(e) }
  }
  private def raw = ovl.raw.asInstanceOf[Ptr[Fl_Overlay_Window]]
  def redrawOverlay(): Unit = fltk.sys.window.Fl_Overlay_Window_redraw_overlay(raw)

  def run(): Unit =
    ovl = OverlayWindow(400, 400, "")
    fltk.sys.window.Fl_Overlay_Window_draw_overlay(raw, drawOverlayCb, null)
    def button(x: Int, y: Int, label: String, key: Char)(cb: => Unit): Button =
      val b = Button(x, y, 100, 100, label)
      b.setCallback(_ => cb)
      b.shortcut = Shortcut(key.toInt)
      b
    buttons = Seq(
      button(50, 50, "wider\n(a)", 'a') { width += 20; redrawOverlay() },
      button(250, 50, "narrower\n(b)", 'b') { width -= 20; redrawOverlay() },
      button(50, 250, "taller\n(c)", 'c') { height += 20; redrawOverlay() },
      button(250, 250, "shorter\n(d)", 'd') { height -= 20; redrawOverlay() },
    )
    ovl.makeResizable(true)
    ovl.end()
    ovl.show()
    redrawOverlay()
    App.run()

  /** Lets FLTK draw, until the overlay shows `want`. */
  private def overlayShows(want: (Int, Int, Int, Int)): Boolean =
    var n = 0
    while drawn != want && n < 50 do
      App.flush(); App.waitFor(0.02); n += 1
    drawn == want

  override def selfTest(): Unit =
    assert(overlayShows((195, 195, 10, 10)), s"overlay shows $drawn after $draws draws")
    val Seq(wider, narrower, taller, shorter) = buttons: @unchecked
    wider.doCallback(); wider.doCallback()
    assert(overlayShows((175, 195, 50, 10)), s"wider: overlay shows $drawn")
    taller.doCallback(); taller.doCallback(); shorter.doCallback()
    narrower.doCallback()
    assert(overlayShows((185, 185, 30, 30)), s"overlay shows $drawn")
    // the shortcuts are the keys in the labels
    assert(buttons.map(_.shortcut) == Seq('a', 'b', 'c', 'd').map(c => Shortcut(c.toInt)), "shortcuts")
