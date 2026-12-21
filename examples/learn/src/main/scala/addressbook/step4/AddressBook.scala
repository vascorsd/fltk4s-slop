// Address book, step 4 of the scala-native-fltk tutorial (docs/manual/tutorial-address-book.md). CC0-1.0: copy freely.

package addressbook.step4

import fltk.*

/** Step 4: many contacts. A list with a search field on the left, the form
  * on the right, and a Tile between them whose border can be dragged.
  */
final class AddressBook:
  var contacts = Vector(
    Contact("Jane", "Doe", "jane@example.org", "+1 555 0100", "1990-04-01", favourite = true),
    Contact("John", "Smith", "john@example.org", category = "Work"),
    Contact("Ana", "Silva", phone = "+351 210 000 000", category = "Family"),
  )
  /** The contact in the form: its index in `contacts`, or None for a new one. */
  var current: Option[Int] = Some(0)
  /** The contact as last saved: Reset goes back to it. */
  def saved: Contact = current.fold(Contact())(contacts)
  /** What the list shows: indices into `contacts`, sorted, matching the search. */
  var shown: Vector[Int] = Vector.empty

  val window = Window(700, 390, "Address book")
  val tile   = Tile(0, 0, 700, 390)

  // ANCHOR: list
  // The left side: search field, list, New and Delete.
  val left = Flex(0, 0, 250, 390).column()
  left.setMargin(10)
  val caption = Frame()
  caption.label = "Search"
  caption.align = Align.Left | Align.Inside
  left.fixed(caption, 20)
  val search = Input()
  left.fixed(search, 28)
  val list = HoldBrowser()
  val listButtons = Flex.row()
  val add    = Button(); add.label = "New"
  val delete = Button(); delete.label = "Delete"
  listButtons.end()
  left.fixed(listButtons, 30)
  left.end()
  // ANCHOR_END: list

  // The right side: the form of step 3.
  val grid = Grid(250, 0, 450, 390)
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

  val status = Frame()
  status.align = Align.Left | Align.Inside | Align.Wrap
  status.labelColor = Color.DarkRed
  grid.setWidget(status, 7 to 7, 0 to 1)

  val buttons = Flex.row()
  Frame()
  val defaults = Button(); defaults.label = "Defaults"
  val reset    = Button(); reset.label = "Reset"
  val save     = ReturnButton(); save.label = "Save"
  for b <- List(defaults, reset, save) do buttons.fixed(b, 80)
  buttons.end()
  grid.setWidget(buttons, 8 to 8, 0 to 1)
  grid.setRowHeight(8, 30)
  grid.setRowWeight(8, 0)
  grid.setColWidth(0, 80)
  grid.setColWeight(0, 0)
  grid.setColWeight(1, 1)
  grid.end()

  tile.end()
  window.resizable(tile)
  window.sizeRange(560, 390)
  window.end()

  def read: Contact = Contact(name.value, surname.value, email.value, phone.value, birthday.value,
    favourite.isChecked, category.choice.getOrElse(""))

  def show(c: Contact): Unit =
    name.value = c.name
    surname.value = c.surname
    email.value = c.email
    phone.value = c.phone
    birthday.value = c.birthday
    favourite.setChecked(c.favourite)
    category.value = Contact.categories.indexOf(c.category)
    changed()

  private val fieldsOf = Map("name" -> List(name, surname), "email" -> List(email), "phone" -> List(phone),
    "birthday" -> List(birthday))
  val Wrong = Color.rgb(255, 215, 215)

  def changed(): Unit =
    val now      = read
    val dirty    = now != saved
    val problems = now.problems
    val title    = if current.isEmpty then "New contact" else saved.title
    window.label = s"$title - Address book${if dirty then " *" else ""}"
    for (key, fields) <- fieldsOf; f <- fields do
      f.color = if problems.contains(key) then Wrong else Color.Background2
      f.redraw()
    // Labels.escape: in a label, "@" starts a symbol ("@->" is an arrow).
    status.label = Labels.escape(problems.values.toList.sorted.mkString("\n"))
    save.active = dirty && problems.isEmpty
    reset.active = dirty
    delete.active = current.isDefined

  // ANCHOR: actions
  /** Refills the list from `contacts` and the search text. */
  def fillList(): Unit =
    val query = search.value.trim.toLowerCase
    shown = contacts.indices.filter(i => contacts(i).title.toLowerCase.contains(query))
      .sortBy(i => contacts(i).title.toLowerCase).toVector
    list.clear()
    shown.foreach(i => list.add(contacts(i).title))
    selectCurrent()

  /** Selects the current contact's line, or none if it isn't shown. */
  def selectCurrent(): Unit =
    current.map(shown.indexOf).filter(_ >= 0) match
      case Some(k) => list.select(k + 1)
      case None    => if list.value > 0 then list.deselect(list.value)

  /** Puts contact `i` (None: a new one) in the form. The list's lines stay. */
  def open(i: Option[Int]): Unit =
    current = i
    show(saved)
    selectCurrent()

  def saveForm(): Unit =
    val c = read
    if c.problems.isEmpty then
      current match
        case Some(i) => contacts = contacts.updated(i, c)
        case None    =>
          contacts = contacts :+ c
          current = Some(contacts.size - 1)
      show(saved)
      fillList() // the title may have changed, and with it the order

  list.setCallback(l => if l.value > 0 then open(Some(shown(l.value - 1))))
  search.when = CallbackTrigger.Changed
  search.setCallback(_ => fillList())
  add.setCallback(_ => open(None))
  delete.setCallback { _ =>
    for i <- current do
      contacts = contacts.patch(i, Nil, 1)
      open(None)
      fillList()
  }
  save.setCallback(_ => saveForm())
  // ANCHOR_END: actions
  reset.setCallback(_ => show(saved))
  defaults.setCallback(_ => show(Contact()))
  for f <- List(name, surname, email, phone, birthday) do f.when = CallbackTrigger.Changed
  for f <- List(name, surname, email, phone, birthday, favourite, category) do f.setCallback(_ => changed())
  show(saved)
  fillList()

object AddressBook:
  def main(args: Array[String]): Unit =
    AddressBook().window.show()
    App.run()
