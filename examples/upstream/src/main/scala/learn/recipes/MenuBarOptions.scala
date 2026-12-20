package learn.recipes

import fltk.*
import harness.Find

/** A menu bar with shortcuts, a greyed-out item, a check item and radio
  * items. Driven with real key presses: FLTK finds the item by its shortcut
  * and picks it as a click would (`Fl_Menu_Bar::handle` with FL_SHORTCUT, then
  * `Fl_Menu_::picked`: a toggle flips, a radio item turns its neighbours off;
  * inactive items are skipped by `Fl_Menu_Item::test_shortcut`, src/Fl_Menu.cxx).
  */
object MenuBarOptions extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/MenuBarOptions.scala",
    "I want a menu bar with shortcuts, a check item and radio items",
    harness.Ref("Erco's FLTK cheat page: toggling menu items", "https://www.seriss.com/people/erco/fltk/"),
    harness.Ref("FLTK examples/menubar-add.cxx", "https://github.com/fltk/fltk/blob/master/examples/menubar-add.cxx"),
  )
  def run(): Unit = _root_.recipes.MenuBarOptions.main(Array.empty)

  override def selfTest(): Unit =
    val window = Find.window
    val menu   = Find.all[MenuBar].head
    val text   = Find.labelled[Frame]("Hello, menus")
    val status = Find.labelled[Frame]("Ready")
    def item(path: String) = menu.findItem(path).getOrElse(throw AssertionError(s"no menu item $path"))
    def save               = item("&File/&Save")
    def sizes              = List("&Small", "&Medium", "&Large").map(s => item(s"&View/$s").value)
    def command(c: Char)   = Find.key(Key.fromChar(c), c.toString, Shortcut.Command) // Cmd-c on a Mac

    assert(!save.active, "Save is active before any change")
    assert(sizes == List(false, true, false) && text.labelSize == 16, s"sizes $sizes, text ${text.labelSize}")
    assert(item("&View/Status &bar").value, "status bar item unchecked at start")

    assert(command('3'), "Cmd-3 not used")
    assert(text.labelSize == 24 && status.label == "Text size 24", s"${text.labelSize}, ${status.label}")
    assert(sizes == List(false, false, true), s"radio items after Cmd-3: $sizes")
    assert(save.active, "Save still greyed out after a change")
    assert(command('s'), "Cmd-S not used")
    assert(status.label == "Saved" && !save.active, s"${status.label}, Save active ${save.active}")
    assert(!command('s'), "Cmd-S picked a greyed-out item")
    assert(status.label == "Saved", status.label)

    // The check item hides the status bar; the Flex gives its room to the text.
    assert(command('/'), "Cmd-/ not used")
    assert(!item("&View/Status &bar").value && !status.visible, "status bar still shown")
    assert(text.y + text.h == window.h, s"text ends at ${text.y + text.h}, window ${window.h}")
    assert(command('/'), "Cmd-/ not used")
    assert(item("&View/Status &bar").value && status.visible, "status bar not shown again")
    assert(status.y + status.h == window.h && text.y + text.h == status.y, s"status at ${status.y}, text ends at ${text.y + text.h}")

    assert(command('n'), "Cmd-N not used")
    assert(text.label == "New document" && save.active, s"${text.label}, Save active ${save.active}")
    assert(command('1') && text.labelSize == 12 && sizes == List(true, false, false), s"after Cmd-1: $sizes")
    assert(command('3') && text.labelSize == 24 && status.label == "Text size 24", status.label)
