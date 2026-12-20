// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** A form whose button is active only while every field is valid. The
  * fields are checked on every keystroke; a field with a wrong value turns
  * red and a line under the form says what is wrong.
  */
object ValidatedForm:
  def main(args: Array[String]): Unit =
    val window = Window(380, 200, "Sign up")
    val name   = Input(80, 20, 280, 30, "Name")
    val email  = Input(80, 60, 280, 30, "Email")
    val age    = IntInput(80, 100, 70, 30, "Age") // digits only
    val hint   = Frame(20, 150, 220, 34)
    val signUp = ReturnButton(250, 150, 110, 34, "Sign up")
    window.end()
    hint.align = Align.Left | Align.Inside | Align.Wrap

    // Each field, its rule, and what to say when the rule is broken.
    case class Rule(field: InputExt, ok: String => Boolean, problem: String):
      def broken: Boolean = !ok(field.value)
    val rules = List(
      Rule(name, _.trim.nonEmpty, "Please type a name."),
      Rule(email, _.matches("""[^@\s]+@[^@\s]+\.[^@\s]+"""), "That email doesn't look right."),
      Rule(age, _.toIntOption.exists(a => a >= 13 && a <= 120), "The age must be 13 to 120."),
    )
    val wrongColor = Color.rgb(255, 210, 210)

    def validate(): Unit =
      for r <- rules do
        // An empty field isn't shown as wrong: the user hasn't got to it yet.
        r.field.color = if r.broken && r.field.value.nonEmpty then wrongColor else Color.Background2
        r.field.redraw()
      hint.label = rules.find(r => r.broken && r.field.value.nonEmpty).fold("")(_.problem)
      hint.labelColor = Color.DarkRed
      signUp.active = !rules.exists(_.broken) // an inactive button ignores clicks and Enter

    for r <- rules do
      r.field.when = CallbackTrigger.Changed // on every keystroke
      r.field.setCallback(_ => validate())
    signUp.setCallback { _ =>
      hint.label = s"Welcome, ${Labels.escape(name.value.trim)}!"
      hint.labelColor = Color.DarkGreen
    }

    validate()
    window.show()
    App.run()
