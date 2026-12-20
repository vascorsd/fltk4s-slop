package moonfltk

import fltk.*
import harness.Find

/** Checks [[MenubarAdd]] from outside: the toggles start as set up, and
  * picking items prints their path names, and the value of a toggle item as
  * the click left it.
  */
object MenubarAddCheck extends harness.Example:
  def source = harness.Source.moonFltk("examples/fltk/menubar-add.lua", harness.Source.fltk("examples/menubar-add.cxx"))
  def run(): Unit = Find.keepingOutput(_root_.moonfltk.MenubarAdd.main(Array.empty))

  override def selfTest(): Unit =
    val menu = Find.all[MenuBar].head
    def item(path: String) = menu.findItem(path).getOrElse(throw AssertionError(s"no menu item '$path'"))
    assert(!item("&Edit/Toggle 1").value)
    assert(item("&Edit/Toggle 2").value, "turned on by set()")
    assert(item("&Edit/Toggle 3").value, "Value flag: on")
    // what a click does (no radio item here: those would be turned on, their siblings off)
    for p <- List("&File/&Open", "&Edit/Toggle 3", "&Help/Google") do Find.pickMenuItem(menu, p)
    val printed = Find.printed
    val paths   = printed.collect { case s"- item pathname is: $p" => p }
    assert(paths == List("&File/&Open", "&Edit/Toggle 3", "&Help/Google"), printed)
    assert(printed.contains("You picked 'Toggle 3'"), printed)
    // only the toggle has a value, and the click turned it off before the callback read it
    assert(printed.filter(_.startsWith("- item value is:")) == List("- item value is: false"), printed)
    assert(!item("&Edit/Toggle 3").value, "Toggle 3 still on")
    assert(menu.mode(menu.findIndex("&Edit/Radio 2")).has(MenuFlag.Radio | MenuFlag.MenuDivider))
