package learn.recipes

import fltk.*
import harness.Find

/** A menu bar with shortcuts, a greyed-out item, a check item and radio
  * items. The check picks items as a click would (harness.Find.pickMenuItem,
  * after `Fl_Menu_::picked`: a toggle flips, a radio item turns its
  * neighbours off). The shortcuts aren't checked: cfltk can't set event data
  * (the keys), nor read an item's shortcut back.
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
    def pick(path: String) = Find.pickMenuItem(menu, path)

    assert(!save.active, "Save is active before any change")
    assert(sizes == List(false, true, false) && text.labelSize == 16, s"sizes $sizes, text ${text.labelSize}")
    assert(item("&View/Status &bar").value, "status bar item unchecked at start")

    // Not checked: the Cmd shortcuts picking the items, and a greyed-out
    // item ignoring its shortcut, as cfltk can't set event data (the keys).
    pick("&View/&Large")
    assert(text.labelSize == 24 && status.label == "Text size 24", s"${text.labelSize}, ${status.label}")
    assert(sizes == List(false, false, true), s"radio items after Large: $sizes")
    assert(save.active, "Save still greyed out after a change")
    pick("&File/&Save")
    assert(status.label == "Saved" && !save.active, s"${status.label}, Save active ${save.active}")

    // The check item hides the status bar; the Flex gives its room to the text.
    pick("&View/Status &bar")
    assert(!item("&View/Status &bar").value && !status.visible, "status bar still shown")
    assert(text.y + text.h == window.h, s"text ends at ${text.y + text.h}, window ${window.h}")
    pick("&View/Status &bar")
    assert(item("&View/Status &bar").value && status.visible, "status bar not shown again")
    assert(status.y + status.h == window.h && text.y + text.h == status.y, s"status at ${status.y}, text ends at ${text.y + text.h}")

    pick("&File/&New")
    assert(text.label == "New document" && save.active, s"${text.label}, Save active ${save.active}")
    pick("&View/&Small")
    assert(text.labelSize == 12 && sizes == List(true, false, false), s"after Small: $sizes")
    pick("&View/&Large")
    assert(text.labelSize == 24 && status.label == "Text size 24", status.label)
