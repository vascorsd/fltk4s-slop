package learn.recipes

import fltk.*
import harness.Find

/** Number fields: a [[Spinner]], [[IntInput]] and [[FloatInput]] (which
  * refuse other characters), and a [[HorValueSlider]] with a step.
  */
object NumberFields extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/NumberFields.scala",
    "I want fields that only take numbers",
    harness.Ref("Fl_Input::handle_key: what numeric inputs accept (FLTK 1.4)",
      "https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/src/Fl_Input.cxx"),
    harness.Ref("TkDocs: spinbox and scale", "https://tkdocs.com/tutorial/morewidgets.html"),
  )
  def run(): Unit = _root_.recipes.NumberFields.main(Array.empty)

  override def selfTest(): Unit =
    val copies         = Find.all[Spinner].head
    val List(from, to) = Find.all[IntInput]: @unchecked
    val margin         = Find.all[FloatInput].head
    val scale          = Find.all[HorValueSlider].head
    val summary        = Find.all[Frame].head
    def typeInto(w: InputExt, text: String): Unit =
      w.value = "" // setting a value from code calls no callback
      assert(w.takeFocus(), s"$w takes no focus")
      Find.typeText(text)

    assert(summary.label == "10 sheets at 100%, with 2.5 cm margins", summary.label)
    // Keys that can't be part of the number are refused (Fl_Input::handle_key,
    // src/Fl_Input.cxx): letters in both, the point in an IntInput.
    typeInto(to, "4.x")
    assert(to.value == "4", s"IntInput took '${to.value}'")
    typeInto(margin, "1.5cm")
    assert(margin.value == "1.5", s"FloatInput took '${margin.value}'")
    // Each accepted key called back (when = Changed).
    assert(summary.label == "4 sheets at 100%, with 1.5 cm margins", summary.label)

    copies.value = 3; copies.doCallback()
    assert(summary.label == "12 sheets at 100%, with 1.5 cm margins", summary.label)
    // setStep(5): the slider rounds to multiples of 5 (Fl_Valuator::round).
    assert(scale.round(88) == 90, s"round(88) = ${scale.round(88)}")
    scale.value = scale.round(88); scale.doCallback()
    assert(summary.label == "12 sheets at 90%, with 1.5 cm margins", summary.label)
    assert(scale.format == "90", s"the slider shows '${scale.format}'")

    // A range that ends before it starts.
    from.value = "5"; from.doCallback()
    assert(summary.label == "Check the pages and the margin.", summary.label)
    from.value = "1"; from.doCallback()
    assert(summary.label == "12 sheets at 90%, with 1.5 cm margins", summary.label)
