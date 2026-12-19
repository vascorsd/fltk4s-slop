package learn.recipes

import fltk.*
import harness.Find

/** A window with a button that counts its clicks: the smallest program that
  * reacts to the user.
  */
object ClickCounter extends harness.Example:
  def source = harness.Source.recipe("recipes/ClickCounter.scala", "I want a button that does something when it's clicked")
  def run(): Unit = _root_.recipes.ClickCounter.main(Array.empty)

  override def selfTest(): Unit =
    val status = Find.labelled[Frame]("Not clicked yet")
    val button = Find.labelled[Button]("Click me")
    button.doCallback()
    assert(status.label == "Clicked 1 time", status.label)
    button.doCallback(); button.doCallback()
    assert(status.label == "Clicked 3 times", status.label)
    // The window was created first, so it contains the other two.
    assert(button.parent == status.parent && button.parent.exists(_.isWindow), "parent")
