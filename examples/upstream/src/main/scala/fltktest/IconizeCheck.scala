package fltktest

import fltk.*
import harness.Find

/** Checks [[Iconize]] from outside: the control window's buttons hide,
  * show and iconize the main window, and show the control window.
  */
object IconizeCheck extends harness.Example:
  def source = harness.Source.fltk("test/iconize.cxx")
  def run(): Unit = _root_.fltktest.Iconize.main(Array.empty)

  override def selfTest(): Unit =
    val mainw   = Find.labelled[Window]("iconize")
    val hide    = Find.labelled[fltk.Button]("hide()")
    val control = hide.window.getOrElse(throw AssertionError("hide() is in no window"))
    val iconize = Find.labelled[fltk.Button]("iconize()")
    val show    = Find.labelled[fltk.Button]("show()")
    val showThis = Find.labelled[fltk.Button]("show this")
    assert(control.raw != mainw.raw, "the buttons are in the main window")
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
