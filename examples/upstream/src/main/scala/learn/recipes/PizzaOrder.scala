package learn.recipes

import fltk.*
import harness.Find

/** Radio buttons (one size) and check boxes (any toppings), and a summary
  * that follows them. The buttons are pressed through their API
  * (harness.Find.press does what a click does): cfltk can't set event data,
  * so no clicks or keys are sent.
  */
object PizzaOrder extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/PizzaOrder.scala",
    "I want check boxes and radio buttons",
    harness.Ref("TkDocs: checkbuttons and radiobuttons", "https://tkdocs.com/tutorial/widgets.html"),
  )
  def run(): Unit = _root_.recipes.PizzaOrder.main(Array.empty)

  override def selfTest(): Unit =
    val List(small, medium, large) = Find.all[RadioRoundButton]: @unchecked
    val cheese  = Find.labelled[CheckButton]("Cheese")
    val olives  = Find.labelled[CheckButton]("Olives")
    val summary = Find.all[Frame].find(_.label.contains("pizza")).get
    // Not checked: the space bar pressing the focused button, as cfltk can't
    // set event data (the key).

    assert(medium.value && !small.value && !large.value, "Medium is not the only size on")
    assert(summary.label == "Medium pizza with no toppings", summary.label)
    // Large turns Medium off: a press turns off the other radio buttons of the
    // same group (Fl_Button::setonly, src/Fl_Button.cxx), so the sizes need a
    // group of their own.
    Find.press(large)
    assert(large.value && !medium.value && !small.value, s"sizes ${List(small, medium, large).map(_.value)}")
    assert(summary.label == "Large pizza with no toppings", summary.label)
    // Check boxes don't affect each other, nor the radio buttons.
    Find.press(olives)
    Find.press(cheese)
    assert(summary.label == "Large pizza with cheese and olives", summary.label)
    Find.press(olives) // unticks it
    assert(!olives.value && cheese.value && large.value, "pressing Olives again")
    assert(summary.label == "Large pizza with cheese", summary.label)
    Find.press(olives)
    // Pressing the size that is on keeps it on.
    Find.press(large)
    assert(large.value && !medium.value, "Large turned off by pressing it again")
    assert(summary.label == "Large pizza with cheese and olives", summary.label)
