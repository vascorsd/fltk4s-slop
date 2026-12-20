package fltktest

import fltk.*
import harness.Find

/** Checks [[Cursor]] from outside: the menu lists every cursor and a custom
  * one, and picking one moves the slider to its number. (The window's cursor
  * itself can't be read back.)
  */
object CursorCheck extends harness.Example:
  def source = harness.Source.fltk("test/cursor.cxx")
  def run(): Unit = _root_.fltktest.Cursor.main(Array.empty)

  override def selfTest(): Unit =
    val choice = Find.labelled[Choice]("Cursor:")
    val slider = Find.labelled[HorValueSlider]("Cursor:")
    def pick(label: String): Unit = { val _ = Find.pickMenuItem(choice, label) }
    assert(choice.size == 23, s"${choice.size} menu entries") // 21 cursors, the custom one, the end marker
    pick("FL_CURSOR_HAND")
    assert(slider.value == 31.0, s"slider ${slider.value}")
    pick("FL_CURSOR_NONE")
    assert(slider.value == 255.0, s"slider ${slider.value}")
    slider.value = 66 // FL_CURSOR_CROSS
    slider.doCallback()
    // custom cursor: an XPM scaled to 16x16 (a missing or unreadable file
    // throws in the callback, which fails the check)
    pick("custom cursor")
    assert(slider.value == 66.0, "the custom cursor has no number")
    pick("FL_CURSOR_DEFAULT")
    assert(slider.value == 0.0, s"slider ${slider.value}")
