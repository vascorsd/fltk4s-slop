package learn.recipes

import fltk.*
import harness.Find

/** Radio buttons (one size) and check boxes (any toppings), and a summary
  * that follows them.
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
    // The space bar on the focused button, as a user would press it.
    // (`value = true` from code would not turn the other radio buttons off.)
    def press(b: Widget): Unit =
      assert(b.takeFocus(), s"$b takes no focus")
      assert(Find.key(Key.fromChar(' '), " "), s"space not used by ${b.label}")

    assert(medium.value && !small.value && !large.value, "Medium is not the only size on")
    assert(summary.label == "Medium pizza with no toppings", summary.label)
    // Large turns Medium off: FLTK turns off the other radio buttons of the
    // same group (Fl_Button::setonly, src/Fl_Button.cxx).
    press(large)
    assert(large.value && !medium.value && !small.value, s"sizes ${List(small, medium, large).map(_.value)}")
    assert(summary.label == "Large pizza with no toppings", summary.label)
    // Check boxes don't affect each other, nor the radio buttons.
    press(olives)
    press(cheese)
    assert(summary.label == "Large pizza with cheese and olives", summary.label)
    press(olives) // unticks it
    assert(!olives.value && cheese.value && large.value, "pressing Olives again")
    assert(summary.label == "Large pizza with cheese", summary.label)
    press(olives)
    // Pressing the size that is on keeps it on.
    press(large)
    assert(large.value && !medium.value, "Large turned off by pressing it again")
    assert(summary.label == "Large pizza with cheese and olives", summary.label)
