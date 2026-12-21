// Address book, step 8 of the scala-native-fltk tutorial (docs/manual/tutorial-address-book.md). CC0-1.0: copy freely.

package addressbook.step8

import fltk.*

/** Step 8: the list becomes a table with columns. Clicking a column's
  * header sorts by it; clicking it again reverses the order.
  */
final class AddressBook(store: Store):
  // The examples only when there's no file yet: deleting them all is kept.
  var contacts = if store.file.exists then store.load() else AddressBook.examples
  /** The contact in the form: its index in `contacts`, or None for a new one. */
  var current: Option[Int] = contacts.indices.headOption
  /** The contact as last saved: Reset goes back to it. */
  def saved: Contact = current.fold(Contact())(contacts)
  /** What the list shows: indices into `contacts`, sorted, matching the search. */
  var shown: Vector[Int] = Vector.empty

  val window = Window(700, 415, "Address book")
  val menu   = MenuBar(0, 0, 700, 25) // its items are added at the end, once the widgets exist
  val tile   = Tile(0, 25, 700, 390)

  // The left side: search field, list, New and Delete.
  val left = Flex(0, 25, 250, 390).column()
  left.setMargin(10)
  val caption = Frame()
  caption.label = "Search"
  caption.align = Align.Left | Align.Inside
  left.fixed(caption, 20)
  val search = Input()
  left.fixed(search, 28)
  val list = TableRow()
  list.end() // a table is a group: stop adding widgets to it
  val listButtons = Flex.row()
  val add    = Button(); add.label = "New"
  val delete = Button(); delete.label = "Delete"
  listButtons.end()
  left.fixed(listButtons, 30)
  left.end()

  // The right side: the form of step 3.
  val grid = Grid(250, 25, 450, 390)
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
  window.sizeRange(560, 415)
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

  // ANCHOR: table
  val columns = List("Surname", "Name", "Category")
  /** The column the list is sorted by, and in which direction. */
  var sortColumn = 0
  var ascending  = true
  def cell(c: Contact, col: Int): String = col match
    case 0 => c.surname
    case 1 => c.name
    case _ => c.category

  list.cols = columns.size
  list.colHeader = true
  list.colResize = true
  list.setColWidthAll(76)
  list.setRowHeightAll(24)
  list.selectMode = TableRowSelectMode.Single

  // The table stores no text: it asks for each cell it shows.
  list.drawCell { (t, context, row, col, x, y, w, h) =>
    context match
      case TableContext.StartPage => Draw.setFont(Font.Helvetica, 14)
      case TableContext.ColHeader =>
        val arrow = if col != sortColumn then "" else if ascending then " ▲" else " ▼"
        Draw.drawBox(BoxType.ThinUpBox, x, y, w, h, t.colHeaderColor)
        Draw.setDrawColor(Color.Black)
        Draw.clipped(x, y, w, h)(Draw.drawTextBox(columns(col) + arrow, x + 4, y, w - 8, h, Align.Left))
      case TableContext.Cell if row < shown.size =>
        val selected = t.rowSelected(row)
        Draw.setDrawColor(if selected then Color.Selection else Color.White)
        Draw.rectf(x, y, w, h)
        Draw.setDrawColor(if selected then Color.White else Color.Black)
        Draw.clipped(x, y, w, h)(Draw.drawTextBox(cell(contacts(shown(row)), col), x + 4, y, w - 8, h, Align.Left))
      case _ => ()
  }

  /** Recomputes which contacts the table shows, and in which order. */
  def fillList(): Unit =
    val query = search.value.trim.toLowerCase
    val found = contacts.indices.filter(i => contacts(i).title.toLowerCase.contains(query))
    val order = found.sortBy(i => (cell(contacts(i), sortColumn).toLowerCase, contacts(i).title.toLowerCase))
    shown = (if ascending then order else order.reverse).toVector
    list.rows = shown.size
    selectCurrent()
    list.redraw()

  /** Selects the current contact's row, or none if it isn't shown. */
  def selectCurrent(): Unit =
    list.selectAllRows(TableRowSelectFlag.Deselect)
    for i <- current; row = shown.indexOf(i) if row >= 0 do list.selectRow(row)

  /** A click on column `col`'s header. */
  def sortBy(col: Int): Unit =
    if col == sortColumn then ascending = !ascending
    else
      sortColumn = col
      ascending = true
    fillList()

  /** A click on row `row`. */
  def clickRow(row: Int): Unit =
    for i <- shown.lift(row) if mayLeave() do open(Some(i))
    // FLTK selects the clicked row after the callback: put the selection
    // right once it has.
    App.execute(() => selectCurrent())

  // FLTK runs the table's callback when it's clicked, and says where.
  list.setCallback { t =>
    t.callbackContext match
      case TableContext.ColHeader => sortBy(t.callbackCol)
      case TableContext.Cell      => clickRow(t.callbackRow)
      case _                      => ()
  }
  // ANCHOR_END: table

  /** Puts contact `i` (None: a new one) in the form. The list's lines stay. */
  def open(i: Option[Int]): Unit =
    current = i
    show(saved)
    selectCurrent()

  /** Saves the form, if it's right. Whether it was saved. */
  def saveForm(): Boolean =
    val c = read
    c.problems.isEmpty && {
      current match
        case Some(i) => contacts = contacts.updated(i, c)
        case None    =>
          contacts = contacts :+ c
          current = Some(contacts.size - 1)
      store.save(contacts)
      show(saved)
      fillList()
      true
    }

  /** Whether the form may be left: nothing is unsaved, or the user says so.
    * Closing the question (Esc, or its close button) is None: stay, as Cancel.
    */
  def mayLeave(): Boolean =
    read == saved || (Dialog.choice2(s"Save the changes to ${read.title}?", "Cancel", "Discard", "Save") match
      case Some(1) => true       // Discard
      case Some(2) => saveForm() // Save: leave only if it could be saved
      case _       => false)

  search.when = CallbackTrigger.Changed
  search.setCallback(_ => fillList())
  add.setCallback(_ => if mayLeave() then open(None))
  // The close button and Esc run the window's callback; by default it hides
  // the window, which ends App.run with the last window.
  window.setCallback(w => if mayLeave() then w.hide())
  delete.setCallback { _ =>
    for i <- current do
      contacts = contacts.patch(i, Nil, 1)
      store.save(contacts)
      open(None)
      fillList()
  }
  save.setCallback(_ => saveForm())
  reset.setCallback(_ => show(saved))
  defaults.setCallback(_ => show(Contact()))
  for f <- List(name, surname, email, phone, birthday) do f.when = CallbackTrigger.Changed
  for f <- List(name, surname, email, phone, birthday, favourite, category) do f.setCallback(_ => changed())
  // "&" underlines the next letter: Alt and that letter open the menu.
  // Shortcut.Command is Cmd on a Mac and Ctrl elsewhere.
  menu.add("&File/&New", Shortcut.Command | 'n')(_ => add.doCallback())
  menu.add("&File/&Save", Shortcut.Command | 's')(_ => saveForm())
  menu.add("&File/&Delete", Shortcut.None, MenuFlag.MenuDivider)(_ => delete.doCallback())
  menu.add("&File/&Quit", Shortcut.Command | 'q')(_ => window.doCallback()) // asks, as the close button
  menu.add("&Edit/&Reset")(_ => reset.doCallback())
  menu.add("&Edit/&Defaults", Shortcut.None, MenuFlag.MenuDivider)(_ => defaults.doCallback())
  menu.add("&Edit/&Find", Shortcut.Command | 'f')(_ => search.takeFocus())

  show(saved)
  fillList()

object AddressBook:
  val examples = Vector(
    Contact("Jane", "Doe", "jane@example.org", "+1 555 0100", "1990-04-01", favourite = true),
    Contact("John", "Smith", "john@example.org", category = "Work"),
    Contact("Ana", "Silva", phone = "+351 210 000 000", category = "Family"),
  )

  def main(args: Array[String]): Unit =
    // In the temp directory, to keep the tutorial tidy; a real program would
    // use Preferences(PrefsRoot.User, vendor, application).userdataPath.
    val dir = java.io.File(System.getProperty("java.io.tmpdir"), "scala-native-fltk-address-book")
    dir.mkdirs()
    AddressBook(Store(dir.getPath)).window.show()
    App.run()
