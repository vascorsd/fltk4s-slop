// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** Pages shown one at a time with Back and Next buttons (a Wizard). Back is
  * greyed out on the first page; on the last one Next becomes Finish.
  */
object WizardPages:
  def main(args: Array[String]): Unit =
    val window = Window(420, 260, "Setup")
    val wizard = Wizard(10, 10, 400, 190)

    // Each page is a group the size of the wizard: the wizard shows one at a time.
    def page[A](title: String)(content: => A): A =
      val group   = Group(10, 10, 400, 190)
      val heading = Frame(30, 25, 360, 30, title)
      heading.labelSize = 18
      heading.align = Align.Left | Align.Inside
      val made = content
      group.end()
      made
    page("Welcome")(Frame(30, 70, 360, 60, "This sets up your profile.\nPress Next to start."))
    val name    = page("Your name")(Input(130, 80, 230, 30, "Name"))
    val summary = page("Done")(Frame(30, 70, 360, 60))
    wizard.end()

    val back = Button(10, 215, 90, 30, "Back")
    val step = Frame(110, 215, 200, 30)
    val next = ReturnButton(320, 215, 90, 30, "Next")
    window.end()

    val last = wizard.childCount - 1
    def update(): Unit =
      val i = wizard.index.getOrElse(0)
      step.label = s"Step ${i + 1} of ${last + 1}"
      if i == 0 then back.deactivate() else back.activate()
      next.label = if i == last then "Finish" else "Next"
      if i == last then
        val who = if name.value.trim.isEmpty then "stranger" else name.value.trim
        summary.label = s"All set. Hello, $who!"

    back.setCallback { _ => wizard.prev(); update() }
    next.setCallback { _ =>
      if wizard.index.contains(last) then window.hide() // Finish
      else { wizard.next(); update() }
    }

    update()
    window.show()
    App.run()
