// Address book, step 3 of the scala-native-fltk tutorial (docs/manual/tutorial-address-book.md). CC0-1.0: copy freely.

package addressbook.step3

import fltk.*

/** Step 3: fields are checked as they are typed. A wrong one turns red, a
  * line under the form says why, and Save waits until all are right.
  */
final class AddressBook:
  /** The contact as last saved: Reset goes back to it. */
  var saved = Contact("Jane", "Doe", "jane@example.org", "+1 555 0100", "1990-04-01", favourite = true)

  val window = Window(420, 390, "Address book")
  val grid   = Grid(0, 0, 420, 390)
  grid.setLayout(rows = 9, cols = 2, margin = 10, gap = 6)

  private def row[W <: Widget](r: Int, caption: String, field: W): W =
    val label = Frame()
    label.label = caption
    label.align = Align.Right | Align.Inside
    grid.setWidget(label, r, 0)
    grid.setWidget(field, r, 1)
    grid.setRowHeight(r, 28)
    grid.setRowWeight(r, 0)
    field

  val name      = row(0, "Name", Input())
  val surname   = row(1, "Surname", Input())
  val email     = row(2, "E-mail", Input())
  val phone     = row(3, "Phone", Input())
  val birthday  = row(4, "Birthday", Input())
  val favourite = row(5, "", CheckButton())
  val category  = row(6, "Category", Choice())
  favourite.label = "Favourite"
  birthday.tooltip = "Year-month-day, like 1990-12-31"
  category.addChoice(Contact.categories.mkString("|"))

  // Under the form: what's wrong, if anything. It takes the spare height.
  val status = Frame()
  status.align = Align.Left | Align.Inside | Align.Wrap
  status.labelColor = Color.DarkRed
  grid.setWidget(status, 7 to 7, 0 to 1)

  // The buttons, in the last row, right-aligned by a spacer.
  val buttons = Flex.row()
  Frame()
  val defaults = Button(); defaults.label = "Defaults"
  val reset    = Button(); reset.label = "Reset"
  val save     = ReturnButton(); save.label = "Save" // Enter presses it
  for b <- List(defaults, reset, save) do buttons.fixed(b, 80)
  buttons.end()
  grid.setWidget(buttons, 8 to 8, 0 to 1)
  grid.setRowHeight(8, 30)
  grid.setRowWeight(8, 0)
  grid.setColWidth(0, 80)
  grid.setColWeight(0, 0)
  grid.setColWeight(1, 1)
  grid.end()
  window.resizable(grid)
  window.sizeRange(300, 390)
  window.end()

  /** What the form holds now. */
  def read: Contact = Contact(name.value, surname.value, email.value, phone.value, birthday.value,
    favourite.isChecked, category.choice.getOrElse(""))

  /** Puts `c` in the form. Setting values from code runs no callbacks. */
  def show(c: Contact): Unit =
    name.value = c.name
    surname.value = c.surname
    email.value = c.email
    phone.value = c.phone
    birthday.value = c.birthday
    favourite.setChecked(c.favourite)
    category.value = Contact.categories.indexOf(c.category)
    changed()

  // ANCHOR: validate
  /** The fields each problem is about. */
  private val fieldsOf = Map("name" -> List(name, surname), "email" -> List(email), "phone" -> List(phone),
    "birthday" -> List(birthday))
  val Wrong = Color.rgb(255, 215, 215)

  /** Something in the form changed: is it different from what's saved, and
    * is it right?
    */
  def changed(): Unit =
    val now      = read
    val dirty    = now != saved
    val problems = now.problems
    window.label = s"${saved.title} - Address book${if dirty then " *" else ""}"
    for (key, fields) <- fieldsOf; f <- fields do
      f.color = if problems.contains(key) then Wrong else Color.Background2
      f.redraw()
    // Labels.escape: in a label, "@" starts a symbol ("@->" is an arrow).
    status.label = Labels.escape(problems.values.toList.sorted.mkString("\n"))
    save.active = dirty && problems.isEmpty
    reset.active = dirty
  // ANCHOR_END: validate

  // Every keystroke in a field, not only Enter, counts as a change.
  for f <- List(name, surname, email, phone, birthday) do f.when = CallbackTrigger.Changed
  for f <- List(name, surname, email, phone, birthday, favourite, category) do f.setCallback(_ => changed())

  save.setCallback { _ => if read.problems.isEmpty then { saved = read; changed() } }
  reset.setCallback(_ => show(saved))
  defaults.setCallback(_ => show(Contact()))
  show(saved)

object AddressBook:
  def main(args: Array[String]): Unit =
    AddressBook().window.show()
    App.run()
