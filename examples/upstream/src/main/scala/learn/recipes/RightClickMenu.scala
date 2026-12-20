package learn.recipes

import fltk.*
import harness.Find

/** A menu that opens on a right click: an invisible Popup3 MenuButton over a
  * frame. A popup MenuButton draws nothing (`Fl_Menu_Button::draw` returns
  * when `type()` is set) and refuses a push from another mouse button
  * (`Fl_Menu_Button::handle`, src/Fl_Menu_Button.cxx), so left clicks reach
  * the widget below. Opening it is a nested loop, so the check picks items
  * as a click would (harness.Find.pickMenuItem) instead.
  */
object RightClickMenu extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/RightClickMenu.scala",
    "I want a menu that opens when I right-click a widget",
    harness.Ref("Erco's FLTK cheat page: right-click context menu", "https://www.seriss.com/people/erco/fltk/"),
  )
  def run(): Unit = _root_.recipes.RightClickMenu.main(Array.empty)

  override def selfTest(): Unit =
    val window = Find.window
    val card   = Find.labelled[Frame]("Right-click me")
    val menu   = Find.all[MenuButton].head
    val plain  = card.color
    assert(menu.typeCode == MenuButtonType.Popup3.code, s"menu type ${menu.typeCode}")
    assert((menu.x, menu.y, menu.w, menu.h) == (card.x, card.y, card.w, card.h), "the menu doesn't cover the card")
    // FLTK offers a click to the last child first (Fl_Group::handle): the menu must come after the card.
    assert(window.find(menu) > window.find(card), "the card is on top of the menu")
    assert(menu.items.flatMap(_.label) == List("Red", "Green", "Blue", "Reset"), s"items ${menu.items.flatMap(_.label)}")

    Find.pickMenuItem(menu, "Green")
    val green = card.color
    assert(card.label == "Green (right-click to change)" && green != plain, s"${card.label}, ${green.toHexString}")
    Find.pickMenuItem(menu, "Reset")
    assert(card.color == plain && card.label == "Plain (right-click to change)", card.label)
    Find.pickMenuItem(menu, "Blue")
    assert(card.color != plain && card.color != green && card.label.startsWith("Blue"), card.label)
