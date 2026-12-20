// Ported from FLTK `test/iconize.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/iconize.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/iconize.cxx: a control window whose buttons hide, iconize and
  * show an empty main window (and show the control window itself).
  */
object Iconize extends harness.Example:
  def source = harness.Source.fltk("test/iconize.cxx")

  private var mainw: Window   = null
  private var control: Window = null
  private var buttons: Seq[fltk.Button] = Nil

  def run(): Unit =
    mainw = Window(200, 200, "iconize")
    mainw.end()
    mainw.show()

    control = Window(120, 120, "")
    val hideButton = fltk.Button(0, 0, 120, 30, "hide()")
    hideButton.setCallback(_ => mainw.hide())
    val iconizeButton = fltk.Button(0, 30, 120, 30, "iconize()")
    iconizeButton.setCallback(_ => mainw.iconize())
    val showButton = fltk.Button(0, 60, 120, 30, "show()")
    showButton.setCallback(_ => mainw.show())
    val showButton2 = fltk.Button(0, 90, 120, 30, "show this")
    showButton2.setCallback(_ => control.show())
    buttons = Seq(hideButton, iconizeButton, showButton, showButton2)
    control.end()
    control.show()
    control.setCallback(_ => App.quit()) // test/iconize.cxx: exit(0)
    App.run()

  override def selfTest(): Unit =
    val Seq(hide, iconize, show, showThis) = buttons: @unchecked
    hide.doCallback()
    assert(!mainw.shown, "hide() didn't hide")
    show.doCallback()
    assert(mainw.shown && mainw.visible, "show() didn't show")
    iconize.doCallback()
    assert(mainw.shown, "an iconized window is still shown()")
    show.doCallback() // de-iconizes
    assert(mainw.shown)
    showThis.doCallback()
    assert(control.shown)
