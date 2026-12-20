package fltkexamples

import fltk.*
import harness.Find

/** Checks [[NativefilechooserSimple]] from outside: the window's tooltip and
  * its right-click (Popup3) menu with "Open File Chooser.." and "Quit". It
  * picks neither: one opens the native dialog (not an FLTK window, it would
  * block the check), the other ends the program.
  */
object NativefilechooserSimpleCheck extends harness.Example:
  def source = harness.Source.fltk("examples/nativefilechooser-simple.cxx")
  def run(): Unit = _root_.fltkexamples.NativefilechooserSimple.main(Array.empty)

  override def selfTest(): Unit =
    val win  = Find.window
    val menu = Find.labelled[MenuButton]("Popup Menu")
    assert(win.tooltip == "Use right-click for popup menu..", s"tooltip '${win.tooltip}'")
    assert(menu.popupType == MenuButtonType.Popup3, s"menu type ${menu.popupType}")
    assert(menu.text(0).contains("Open File Chooser..") && menu.text(1).contains("Quit"), s"items ${menu.items.map(_.label)}")
