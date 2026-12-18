// Written for this repository's manual (docs/manual/recipes.md). CC0-1.0 (LICENSE). See NOTICE.md.

package recipes

import fltk.*

// ANCHOR: model
/** What the form edits. Plain data: easy to compare, copy and check. */
final case class Profile(name: String, email: String, age: Int, country: String, newsletter: Boolean):
  def problems: List[String] =
    List(
      Option.when(name.trim.isEmpty)("A name is needed."),
      Option.when(!email.matches("""[^@\s]+@[^@\s]+\.[^@\s]+"""))("The email doesn't look right."),
    ).flatten

object Profile:
  val countries = List("Portugal", "Spain", "France", "Germany", "Other")
  val defaults  = Profile("", "", 30, "Portugal", newsletter = false)
// ANCHOR_END: model

/** A settings form with the four usual buttons: Save (checks the fields
  * first), Reset (back to the last saved values), Defaults, and Back (asks
  * before throwing away unsaved changes). Save and Reset are only active
  * while there are unsaved changes.
  */
object SettingsForm extends harness.Example:
  def source = harness.Source.recipe("I want a form with Save, Reset, Defaults and Back buttons")

  // test-only: the self-test drives the form through these
  private var nameIn: Input = null; private var emailIn: Input = null; private var ageIn: Spinner = null // test-only
  private var countryIn: Choice = null; private var newsIn: CheckButton = null; private var statusOut: Frame = null // test-only
  private var saveB: ReturnButton = null; private var resetB: Button = null; private var defaultsB: Button = null // test-only
  private var savedNow: () => Profile = null; private var window: Window = null // test-only

  def run(): Unit =
    // ANCHOR: ui
    val window = Window(440, 300, "Profile")
    val column = Flex(0, 0, 440, 300).column()
    column.setMargin(12)
    column.setPad(8)

    // One labelled row: a caption on the left, the field filling the rest.
    def field[W <: Widget](caption: String)(make: => W): W =
      val row   = Flex.row()
      val label = Frame()
      label.label = caption
      label.align = Align.Right | Align.Inside
      row.fixed(label, 80)
      val w = make
      row.end()
      column.fixed(row, 30)
      w

    val name    = field("Name")(Input())
    val email   = field("Email")(Input())
    val age     = field("Age")(Spinner())
    val country = field("Country")(Choice())
    val news    = field("")(CheckButton())
    news.label = "Send me the newsletter"
    age.setRange(0, 130)
    age.step = 1
    country.addChoice(Profile.countries.mkString("|"))

    val status = Frame() // takes the free space between the fields and the buttons
    status.align = Align.Left | Align.Inside

    val buttons = Flex.row()
    val back     = Button(); back.label = "Back"
    Frame()                 // a spacer: pushes the other three to the right
    val defaults = Button(); defaults.label = "Defaults"
    val reset    = Button(); reset.label = "Reset"
    val save     = ReturnButton(); save.label = "Save" // Enter presses it
    for b <- List(back, defaults, reset, save) do buttons.fixed(b, 80)
    buttons.end()
    column.fixed(buttons, 30)
    column.end()
    window.end()
    window.resizable(column)

    // Widgets <-> data
    def current = Profile(name.value, email.value, age.value.toInt, country.choice.getOrElse(""), news.isChecked)
    def show(p: Profile): Unit =
      name.value = p.name
      email.value = p.email
      age.value = p.age
      country.value = Profile.countries.indexOf(p.country)
      news.setChecked(p.newsletter)

    var saved = Profile.defaults
    def refresh(): Unit = // Save and Reset only make sense with unsaved changes
      val changed = current != saved
      for b <- List(save, reset) do if changed then b.activate() else b.deactivate()
    def tell(text: String, color: Color): Unit =
      status.label = text
      status.labelColor = color

    for w <- List(name, email) do w.when = CallbackTrigger.Changed // on every keystroke
    for w <- List(name, email, age, country, news) do w.setCallback(_ => { tell("", Color.Foreground); refresh() })

    save.setCallback { _ =>
      current.problems match
        case Nil =>
          saved = current
          tell("Saved.", Color.DarkGreen)
        case problems => tell(problems.mkString(" "), Color.DarkRed)
      refresh()
    }
    reset.setCallback { _ => show(saved); tell("Back to the saved values.", Color.Foreground); refresh() }
    defaults.setCallback { _ => show(Profile.defaults); tell("Defaults (not saved yet).", Color.Foreground); refresh() }

    def leave(): Unit =
      val discard = current == saved || Dialog.choice("Discard your changes?", "Keep editing", "Discard") == 1
      if discard then window.hide()
    back.setCallback(_ => leave())
    window.setCallback(_ => leave()) // the window's close button and Esc, too

    show(saved)
    refresh()
    nameIn = name; emailIn = email; ageIn = age; countryIn = country; newsIn = news; statusOut = status // test-only
    saveB = save; resetB = reset; defaultsB = defaults; savedNow = () => saved; this.window = window // test-only
    window.show()
    App.run()
    // ANCHOR_END: ui

  override def selfTest(): Unit =
    assert(!saveB.active && !resetB.active, "Save/Reset active with nothing changed")
    // Type a name: callbacks run on every change, so Save becomes active.
    nameIn.value = "Ada"; nameIn.doCallback()
    assert(saveB.active && resetB.active, "Save/Reset not active after a change")
    // An invalid email is refused, and nothing is saved.
    emailIn.value = "ada@"; emailIn.doCallback()
    saveB.doCallback()
    assert(statusOut.label.contains("email"), statusOut.label)
    assert(savedNow() == Profile.defaults, "saved despite a bad email")
    // A valid one is saved; Save and Reset go inactive again.
    emailIn.value = "ada@example.org"; emailIn.doCallback()
    ageIn.value = 36; ageIn.doCallback()
    countryIn.value = 2; countryIn.doCallback()
    newsIn.setChecked(true); newsIn.doCallback()
    saveB.doCallback()
    assert(statusOut.label == "Saved.", statusOut.label)
    assert(savedNow() == Profile("Ada", "ada@example.org", 36, "France", newsletter = true), savedNow().toString)
    assert(!saveB.active && !resetB.active, "Save/Reset active right after saving")
    // Defaults fills the fields without saving; Reset brings the saved values back.
    defaultsB.doCallback()
    assert(nameIn.value == "" && ageIn.value == 30 && countryIn.choice.contains("Portugal"), "defaults")
    assert(savedNow().name == "Ada" && saveB.active, "defaults should not save")
    resetB.doCallback()
    assert(nameIn.value == "Ada" && newsIn.isChecked && countryIn.choice.contains("France"), "reset")
    assert(!saveB.active, "Save active after Reset")
    // The model on its own.
    assert(Profile.defaults.problems.size == 2, Profile.defaults.problems.toString)
    assert(window.visible, "window")
