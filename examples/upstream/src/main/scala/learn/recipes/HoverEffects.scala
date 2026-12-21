package learn.recipes

import fltk.*
import harness.Find

/** Hover: Enter lights a button and is accepted (so FLTK will send Leave),
  * Leave puts the colour back. The events are sent to the widget directly.
  */
object HoverEffects extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/HoverEffects.scala",
    "I want hover effects: a widget that changes when the mouse is over it",
  )
  def run(): Unit = _root_.recipes.HoverEffects.main(Array.empty)

  import _root_.recipes.HoverEffects.{Lit, Normal}

  override def selfTest(): Unit =
    val buttons = Find.all[Button]
    assert(buttons.map(_.label) == List("New", "Open", "Save") && buttons.forall(_.color == Normal), "at the start")
    val open = buttons(1)
    assert(open.handleEvent(Event.Enter) && open.color == Lit, s"Enter: ${open.color.toHexString}")
    assert(buttons(0).color == Normal && buttons(2).color == Normal, "another button lit")
    assert(open.handleEvent(Event.Leave) && open.color == Normal, s"Leave: ${open.color.toHexString}")
    open.handleEvent(Event.Enter) // lit, for the screenshot
