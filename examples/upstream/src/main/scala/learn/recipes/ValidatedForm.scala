package learn.recipes

import fltk.*
import harness.Find

/** A form whose button is active only while every field is valid, checked on
  * every change, with wrong fields shown red. The fields are filled in and
  * the button pressed through their API: cfltk can't set event data, so no
  * keys are typed.
  */
object ValidatedForm extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/ValidatedForm.scala",
    "I want a button that is enabled only while the form is valid",
    harness.Ref("7GUIs: Flight Booker", "https://eugenkiss.github.io/7guis/tasks/"),
    harness.Ref("Elm guide: Forms", "https://guide.elm-lang.org/architecture/forms.html"),
  )
  def run(): Unit = _root_.recipes.ValidatedForm.main(Array.empty)

  override def selfTest(): Unit =
    val List(name, email) = Find.all[Input]: @unchecked
    val age    = Find.all[IntInput].head
    val signUp = Find.labelled[ReturnButton]("Sign up")
    val hint   = Find.all[Frame].head
    def red(w: Widget) = w.color != Color.Background2

    assert(!signUp.active, "Sign up active on an empty form")
    assert(!red(name) && !red(email) && !red(age) && hint.label == "", "empty fields shown as wrong")
    assert(List(name, email, age).forall(_.when == CallbackTrigger.Changed), "a field doesn't call back on every key")

    // The email is wrong until it has a dot.
    Find.enter(name, "Ada")
    Find.enter(email, "ada@example")
    assert(red(email) && !red(name), "only the email should be red")
    assert(hint.label == "That email doesn't look right.", hint.label)
    Find.enter(age, "36")
    assert(!signUp.active, "Sign up active with a wrong email")
    // Not checked: the IntInput refusing a letter, and Enter not pressing an
    // inactive Sign up, as cfltk can't set event data (the keys).

    Find.enter(email, "ada@example.org")
    assert(signUp.active && !red(email) && hint.label == "", s"valid form: active ${signUp.active}, '${hint.label}'")
    Find.press(signUp)
    assert(hint.label == "Welcome, Ada!", hint.label)

    // Out of range is wrong too.
    age.value = "7"; age.doCallback()
    assert(red(age) && !signUp.active && hint.label == "The age must be 13 to 120.", hint.label)

    // For the screenshot: one wrong field, and the button greyed out.
    age.value = "36"; age.doCallback()
    email.value = "ada@example"; email.doCallback()
    assert(red(email) && !red(age) && !signUp.active, "final state")
