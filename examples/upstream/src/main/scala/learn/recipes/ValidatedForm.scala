package learn.recipes

import fltk.*
import harness.Find

/** A form whose button is active only while every field is valid, checked on
  * every keystroke, with wrong fields shown red.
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
    def typeInto(w: Widget, text: String): Unit =
      assert(w.takeFocus(), s"$w takes no focus")
      Find.typeText(text)

    assert(!signUp.active, "Sign up active on an empty form")
    assert(!red(name) && !red(email) && !red(age) && hint.label == "", "empty fields shown as wrong")

    // Typing calls back on every key: the email is wrong until it has a dot.
    typeInto(name, "Ada")
    typeInto(email, "ada@example")
    assert(red(email) && !red(name), "only the email should be red")
    assert(hint.label == "That email doesn't look right.", hint.label)
    // An IntInput refuses the letter (Fl_Input::handle_key, src/Fl_Input.cxx).
    typeInto(age, "3x6")
    assert(age.value == "36", s"age '${age.value}'")
    assert(!signUp.active, "Sign up active with a wrong email")
    // Enter doesn't press an inactive button (Fl_Group::handle sends shortcuts
    // only to widgets that take events, src/Fl_Group.cxx).
    Find.key(Key.Enter)
    assert(!hint.label.startsWith("Welcome"), "an inactive Sign up was pressed")

    typeInto(email, ".org")
    assert(email.value == "ada@example.org", email.value)
    assert(signUp.active && !red(email) && hint.label == "", s"valid form: active ${signUp.active}, '${hint.label}'")
    assert(Find.key(Key.Enter), "Enter was not used")
    assert(hint.label == "Welcome, Ada!", hint.label)

    // Out of range is wrong too.
    age.value = "7"; age.doCallback()
    assert(red(age) && !signUp.active && hint.label == "The age must be 13 to 120.", hint.label)

    // For the screenshot: one wrong field, and the button greyed out.
    age.value = "36"; age.doCallback()
    email.value = "ada@example"; email.doCallback()
    assert(red(email) && !red(age) && !signUp.active, "final state")
