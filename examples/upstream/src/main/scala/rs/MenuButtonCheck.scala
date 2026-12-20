package rs

import fltk.*
import harness.Find

/** Checks [[MenuButton]] from outside: a right-click popup with three items
  * (the tabs dropped from their labels), and picking the 2nd prints it.
  */
object MenuButtonCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/menubutton.rs")
  def run(): Unit = _root_.rs.MenuButton.main(Array.empty)

  override def selfTest(): Unit =
    val menu = Find.all[fltk.MenuButton].head
    // 3 items plus the array terminator
    assert(menu.size == 4, s"size ${menu.size}")
    assert(menu.typeCode == MenuButtonType.Popup3.code)
    // add() takes what follows a tab as the shortcut: the labels lose the "\t"
    assert(menu.text(1).contains("2nd menu item"), s"text(1) = ${menu.text(1)}")
    // what picking the 2nd item does: value set, then the menu's callback
    assert(menu.setValue(1))
    val out = java.io.ByteArrayOutputStream()
    Console.withOut(out)(menu.doCallback())
    assert(out.toString == "2nd menu item\n", s"printed '$out'")
    assert(menu.findIndex("3rd menu item") == 2)
