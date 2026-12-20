package fltktest

import fltk.*
import harness.Find

/** Checks [[Button]] from outside: three buttons with `&` shortcuts in their
  * labels; Beep and "no op" can be pressed (a beep can't be heard from here).
  */
object ButtonCheck extends harness.Example:
  def source = harness.Source.fltk("test/button.cxx")
  def run(): Unit = _root_.fltktest.Button.main(Array.empty)

  override def selfTest(): Unit =
    val buttons = Find.all[fltk.Button]
    assert(buttons.map(_.label) == Seq("&Beep", "&no op", "E&xit"), buttons.map(_.label).toString)
    Find.labelled[fltk.Button]("&Beep").doCallback()
    Find.labelled[fltk.Button]("&no op").doCallback() // no callback of its own: FLTK's default does nothing
    assert(Find.window.shown, "a button other than Exit closed the window")
    // (Exit isn't pressed: it ends the program)
