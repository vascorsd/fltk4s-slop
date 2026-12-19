package learn.recipes

import fltk.*
import harness.Find
import _root_.recipes.Profile

/** A settings form with the four usual buttons: Save (checks the fields
  * first), Reset (back to the last saved values), Defaults, and Back (asks
  * before throwing away unsaved changes). Save and Reset are only active
  * while there are unsaved changes.
  */
object SettingsForm extends harness.Example:
  def source = harness.Source.recipe("recipes/SettingsForm.scala", "I want a form with Save, Reset, Defaults and Back buttons")
  def run(): Unit = _root_.recipes.SettingsForm.main(Array.empty)

  override def selfTest(): Unit =
    val List(name, email) = Find.all[Input].filter(_.getClass == classOf[Input]): @unchecked
    val age      = Find.all[Spinner].head
    val country  = Find.all[Choice].head
    val news     = Find.labelled[CheckButton]("Send me the newsletter")
    val save     = Find.labelled[ReturnButton]("Save")
    val reset    = Find.labelled[Button]("Reset")
    val defaults = Find.labelled[Button]("Defaults")
    val status   = Find.all[Frame].find(f => f.label == "" && f.w > 300).get // the status line
    def edit(w: Widget)(set: => Unit): Unit = { set; w.doCallback() }

    assert(!save.active && !reset.active, "Save/Reset active with nothing changed")
    // Type a name: callbacks run on every change, so Save becomes active.
    edit(name)(name.value = "Ada")
    assert(save.active && reset.active, "Save/Reset not active after a change")
    // An invalid email is refused.
    edit(email)(email.value = "ada@")
    save.doCallback()
    assert(status.label.contains("email"), status.label)
    assert(save.active, "saved despite a bad email")
    // A valid one is saved; Save and Reset go inactive again.
    edit(email)(email.value = "ada@example.org")
    edit(age)(age.value = 36)
    edit(country)(country.value = 2)
    edit(news)(news.setChecked(true))
    save.doCallback()
    assert(status.label == "Saved.", status.label)
    assert(!save.active && !reset.active, "Save/Reset active right after saving")
    // Defaults fills the fields without saving; Reset brings the saved values back.
    defaults.doCallback()
    assert(name.value == "" && age.value == 30 && country.choice.contains("Portugal"), "defaults")
    assert(save.active, "defaults should be an unsaved change")
    reset.doCallback()
    assert(name.value == "Ada" && email.value == "ada@example.org" && age.value == 36, "reset")
    assert(news.isChecked && country.choice.contains("France"), "reset")
    assert(!save.active, "Save active after Reset")
    // The model on its own.
    assert(Profile.defaults.problems.size == 2, Profile.defaults.problems.toString)
