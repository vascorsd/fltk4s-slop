package learn.recipes

import fltk.*
import harness.Find

/** A feet and metres converter that converts both ways on every keystroke. */
object FeetToMetres extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/FeetToMetres.scala",
    "I want a unit converter (feet to metres)",
    harness.Ref("TkDocs: a first (real) example", "https://tkdocs.com/tutorial/firstexample.html"),
    harness.Ref("7GUIs: Temperature Converter", "https://eugenkiss.github.io/7guis/tasks/"),
  )
  def run(): Unit = _root_.recipes.FeetToMetres.main(Array.empty)

  override def selfTest(): Unit =
    val List(feet, metres) = Find.all[FloatInput]: @unchecked
    def typeInto(w: InputExt, text: String): Unit =
      w.value = ""
      assert(w.takeFocus(), s"$w takes no focus")
      Find.typeText(text)

    typeInto(feet, "10")
    assert(metres.value == "3.048", s"10 ft = '${metres.value}' m")
    // The other way. 1.0001 m is 3.281 ft once rounded, and 3.281 ft would be
    // 1 m: if setting a value ran the callback (Fl_Input_::static_value,
    // src/Fl_Input_.cxx, doesn't), the metres would be rewritten.
    typeInto(metres, "1.0001")
    assert(feet.value == "3.281", s"1.0001 m = '${feet.value}' ft")
    assert(metres.value == "1.0001", s"the metres were rewritten: '${metres.value}'")
    // Half-typed numbers leave the other field alone.
    typeInto(feet, "-")
    assert(metres.value == "1.0001", s"after '-': '${metres.value}'")
    Find.typeText("2")
    assert(metres.value == "-0.61", s"-2 ft = '${metres.value}' m")
    // Emptying one field empties the other.
    feet.value = ""; feet.doCallback()
    assert(metres.value == "", s"metres '${metres.value}' for no feet")

    typeInto(feet, "6")
    assert(metres.value == "1.829", s"6 ft = '${metres.value}' m")
