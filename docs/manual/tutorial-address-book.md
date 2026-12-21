# An address book: forms, lists and files

This chapter builds an address book in eight steps. It starts with a form, then reads and writes a
`Contact` through it, checks the fields as they're typed, and adds a searchable list. Then it asks
before unsaved changes are lost, adds a menu bar, keeps the contacts in a file, and turns the list
into a sortable table. It follows [the 7GUIs](tutorial-7guis.md), whose CRUD task is a smaller
version of the same idea, but doesn't need it.

Each step is a directory in `examples/learn/src/main/scala/addressbook/` (`step1` to `step8`) that
compiles with fltk-core alone. Run one with

```sh
examples/learn/run.sh addressbook.step8.AddressBook
```

The code below is copied from those files by `tools/gen-book.py`, which refuses to build the manual
if they differ. From step 3 on, only the new parts are shown; each step's directory has the whole
program. `examples/upstream/smoke.sh learn/addressbook` checks every step. From step 2 on, the window
is a class whose fields are its widgets, so a check can reach them and call what a click would.

## Step 1: the form

<!-- snippet: ../../examples/learn/src/main/scala/addressbook/step1/AddressBook.scala -->
```scala
package addressbook.step1

import fltk.*

/** Step 1: the form alone, laid out by a Grid. */
object AddressBook:
  val categories = List("Family", "Friends", "Work", "Other")

  def main(args: Array[String]): Unit =
    val window = Window(420, 290, "Address book")
    val grid   = Grid(0, 0, 420, 290)
    grid.setLayout(rows = 8, cols = 2, margin = 10, gap = 6)

    // One row of the form: a caption on the left, the field on the right.
    def row[W <: Widget](r: Int, caption: String, field: W): W =
      val label = Frame()
      label.label = caption
      label.align = Align.Right | Align.Inside
      grid.setWidget(label, r, 0)
      grid.setWidget(field, r, 1)
      grid.setRowHeight(r, 28)
      grid.setRowWeight(r, 0) // a fixed height: extra space goes to the last row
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
    category.addChoice(categories.mkString("|"))
    category.value = 1

    // The captions keep their width; the fields take the rest.
    grid.setColWidth(0, 80)
    grid.setColWeight(0, 0)
    grid.setColWeight(1, 1)
    grid.end()

    window.resizable(grid)
    window.sizeRange(300, 290)
    window.end()
    window.show()
    App.run()
```

![Step 1](../screenshots/learn_addressbook_step1.png)

- **A `Grid` lines up captions and fields.** `row` puts a caption in column 0 and a field in column
  1, then fixes the row's height. A widget made while the grid is open becomes its child, and
  `setWidget` says which cell it goes in. Sizes given to the widgets don't matter: the grid sets them.
- **Weights decide who gets the spare room.** Column 0 has weight 0 and a width of 80, so the
  captions keep their size, and column 1 takes all the extra width. The field rows have weight 0
  too, so extra height goes to the empty last row, and the form stays at the top.
- `sizeRange(300, 290)` stops the window from shrinking below what the form needs.

## Step 2: a Contact, in and out of the form

The form edits plain data:

<!-- snippet: ../../examples/learn/src/main/scala/addressbook/step2/Contact.scala -->
```scala
package addressbook.step2

/** One person in the address book: the fields as typed, plain data. */
final case class Contact(
    name: String = "",
    surname: String = "",
    email: String = "",
    phone: String = "",
    birthday: String = "",
    favourite: Boolean = false,
    category: String = "Friends",
):
  /** "Surname, Name", for titles and lists. */
  def title: String = Seq(surname, name).map(_.trim).filter(_.nonEmpty).mkString(", ") match
    case "" => "(no name)"
    case t  => t

object Contact:
  val categories = List("Family", "Friends", "Work", "Other")
```

<!-- snippet: ../../examples/learn/src/main/scala/addressbook/step2/AddressBook.scala -->
```scala
package addressbook.step2

import fltk.*

/** Step 2: the form shows a Contact and reads one back. Save, Reset and
  * Defaults; a `*` in the title while there are unsaved changes.
  */
final class AddressBook:
  /** The contact as last saved: Reset goes back to it. */
  var saved = Contact("Jane", "Doe", "jane@example.org", "+1 555 0100", "1990-04-01", favourite = true)

  val window = Window(420, 330, "Address book")
  val grid   = Grid(0, 0, 420, 330)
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
  window.sizeRange(300, 330)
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

  /** Something in the form changed: is it different from what's saved? */
  def changed(): Unit =
    window.label = s"${saved.title} - Address book${if read != saved then " *" else ""}"

  // Every keystroke in a field, not only Enter, counts as a change.
  for f <- List(name, surname, email, phone, birthday) do f.when = CallbackTrigger.Changed
  for f <- List(name, surname, email, phone, birthday, favourite, category) do f.setCallback(_ => changed())

  save.setCallback { _ => saved = read; changed() }
  reset.setCallback(_ => show(saved))
  defaults.setCallback(_ => show(Contact()))
  show(saved)

object AddressBook:
  def main(args: Array[String]): Unit =
    AddressBook().window.show()
    App.run()
```

![Step 2](../screenshots/learn_addressbook_step2.png)

- **`show` and `read` are the only bridge** between the widgets and the data. Everything else
  compares `Contact`s, which are case classes, so `==` compares every field.
- **Setting a value from code runs no callback.** `show` can fill the form without each field
  reporting a change. It calls `changed()` once at the end.
- **`CallbackTrigger.Changed`** runs an input's callback on every keystroke, so the `*` in the
  title appears and disappears as you type. Undoing an edit by hand removes the `*` again, because
  the form is compared with the saved contact, not flagged on the first change.
- **`ReturnButton`** is a button that Enter presses, unless the focused widget uses Enter itself.
  An `Input` uses it only when its `when` includes `CallbackTrigger.EnterKey`.
- The buttons sit in a `Flex` row inside the grid's last row. An empty `Frame` first takes the free
  space, which pushes the buttons to the right.

## Step 3: checking as you type

`Contact` learns what's wrong with it:

<!-- snippet: ../../examples/learn/src/main/scala/addressbook/step3/Contact.scala -->
```scala
package addressbook.step3

import java.time.LocalDate

import scala.util.Try

/** One person in the address book: the fields as typed, plain data. */
final case class Contact(
    name: String = "",
    surname: String = "",
    email: String = "",
    phone: String = "",
    birthday: String = "",
    favourite: Boolean = false,
    category: String = "Friends",
):
  /** "Surname, Name", for titles and lists. */
  def title: String = Seq(surname, name).map(_.trim).filter(_.nonEmpty).mkString(", ") match
    case "" => "(no name)"
    case t  => t

  /** What's wrong, by field; empty when the contact can be saved. */
  def problems: Map[String, String] =
    List(
      Option.when(name.trim.isEmpty && surname.trim.isEmpty)("name" -> "A name or a surname is needed."),
      Option.when(email.nonEmpty && !email.matches("""[^@\s]+@[^@\s]+\.[^@\s]+"""))(
        "email" -> "An e-mail looks like jane@example.org."),
      Option.when(phone.nonEmpty && !phone.matches("""\+?[0-9 ()-]{3,}"""))(
        "phone" -> "A phone number has digits, spaces and + ( ) - only."),
      Option.when(birthday.nonEmpty && !Contact.isPastDate(birthday))(
        "birthday" -> "A birthday is a date like 1990-12-31, not in the future."),
    ).flatten.toMap

object Contact:
  val categories = List("Family", "Friends", "Work", "Other")

  /** A real date (no 30 February), today or before. */
  def isPastDate(s: String): Boolean = Try(LocalDate.parse(s)).toOption.exists(!_.isAfter(LocalDate.now()))
```

The window marks the wrong fields and explains why, under the form:

<!-- snippet: ../../examples/learn/src/main/scala/addressbook/step3/AddressBook.scala#validate -->
```scala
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
```

![Step 3](../screenshots/learn_addressbook_step3.png)

- **The rules live in the model.** `problems` is a map from a field to a message, so the window
  only has to colour fields and show text. It is plain Scala, testable without a window.
- `LocalDate.parse` refuses dates that don't exist, like 30 February. A date in the future is
  refused too.
- **`color` is the field's background.** Changing it doesn't redraw the widget, so `redraw()`
  follows.
- **`@` in a label starts a symbol.** The status message contains `jane@example.org`, and without
  `Labels.escape` FLTK would draw "An e-mail looks like jane" and nothing after it. See
  [Gotchas](gotchas.md).
- **Save and Reset are inactive when they'd do nothing**, and Save also while something is wrong.
  An inactive button is drawn grey and ignores clicks.

## Step 4: a list, and a search field

The window grows a left side: a search field, a list of the contacts, New and Delete. A `Tile`
holds both sides, and dragging the border between them resizes both.

<!-- snippet: ../../examples/learn/src/main/scala/addressbook/step4/AddressBook.scala#list -->
```scala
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
```

The contacts are a `Vector`, and the form edits one of them (`current`), or a new one (`None`):

<!-- snippet: ../../examples/learn/src/main/scala/addressbook/step4/AddressBook.scala#actions -->
```scala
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
```

![Step 4](../screenshots/learn_addressbook_step4.png)

- **The list shows `shown`, not `contacts`.** `shown` holds the indices of the contacts that
  match the search, sorted by title. Line `k` of the list is `contacts(shown(k - 1))`, because
  browser lines start at 1.
- **Refill the list when its contents change, not on every click.** Clicking a line only opens
  that contact and moves the selection. fltk-core refuses to `clear` a browser from inside that
  browser's own callback: when the keyboard moves the selection, FLTK still uses the selected
  line after the callback returns ([Findings §11](../FINDINGS.md#11-bugs-found-in-this-repos-own-code-fixed)). Refilling on Save, Delete and search keeps the list in step
  with the data.
- **A `Tile`'s children must cover it exactly**: here a `Flex` column on the left and the `Grid`
  on the right. The tile moves the border between them, and each lays out its own children.

## Step 5: don't lose changes

Opening another contact, starting a new one, or closing the window now asks first:

<!-- snippet: ../../examples/learn/src/main/scala/addressbook/step5/AddressBook.scala#ask -->
```scala
// During the list's callback FLTK still uses its lines, and fltk-core
// refuses to clear them: a refill asked for then (Save in the question
// below) waits until the callback is over.
private var inListCallback = false
def refillList(): Unit = if inListCallback then App.execute(() => fillList()) else fillList()

/** Whether the form may be left: nothing is unsaved, or the user says so.
  * Closing the question (Esc, or its close button) is None: stay, as Cancel.
  */
def mayLeave(): Boolean =
  read == saved || (Dialog.choice2(s"Save the changes to ${read.title}?", "Cancel", "Discard", "Save") match
    case Some(1) => true       // Discard
    case Some(2) => saveForm() // Save: leave only if it could be saved
    case _       => false)

list.setCallback { l =>
  // Which contact was clicked, before the question: saving refills the list.
  val clicked = Option.when(l.value > 0)(shown(l.value - 1))
  inListCallback = true
  try
    if clicked.isDefined && mayLeave() then open(clicked)
    else selectCurrent() // back to the contact still in the form
  finally inListCallback = false
}
search.when = CallbackTrigger.Changed
search.setCallback(_ => fillList())
add.setCallback(_ => if mayLeave() then open(None))
// The close button and Esc run the window's callback; by default it hides
// the window, which ends App.run with the last window.
window.setCallback(w => if mayLeave() then w.hide())
```

![Step 5](../screenshots/learn_addressbook_step5.png)

- **`Dialog.choice2` returns `None` when the question is closed** with Escape or its close button,
  so closing it is never taken for one of the answers. `Dialog.choice` would return 0 then, the
  first button. Here that's Cancel, the safe one, but `choice2` doesn't depend on the order.
- **The dialog waits for an answer**, running its own event loop, so `mayLeave` simply returns
  the decision.
- **Remember the click before asking.** The list callback reads which contact was clicked first.
  Answering Save refills the list, and its line numbers can change.
- **Saving from inside the list's callback** must not clear the list (step 4), so `refillList`
  hands the refill to `App.execute`, which runs it once the callback is over.
- **The window's callback** runs for its close button and for Escape. Without one, FLTK hides the
  window, and `App.run` returns when the last window is hidden. With one, the window stays until
  the callback hides it.
- The check answers the real dialog: just before the action that asks, it starts a timer, and the
  timer presses the dialog's button. Timers keep running inside the dialog's event loop.

## Step 6: a menu bar

The window gets 25 pixels taller for a `MenuBar`, and everything else moves down. Its items call
what the buttons do:

<!-- snippet: ../../examples/learn/src/main/scala/addressbook/step6/AddressBook.scala#menu -->
```scala
// "&" underlines the next letter: Alt and that letter open the menu.
// Shortcut.Command is Cmd on a Mac and Ctrl elsewhere.
menu.add("&File/&New", Shortcut.Command | 'n')(_ => add.doCallback())
menu.add("&File/&Save", Shortcut.Command | 's')(_ => saveForm())
menu.add("&File/&Delete", Shortcut.None, MenuFlag.MenuDivider)(_ => delete.doCallback())
menu.add("&File/&Quit", Shortcut.Command | 'q')(_ => window.doCallback()) // asks, as the close button
menu.add("&Edit/&Reset")(_ => reset.doCallback())
menu.add("&Edit/&Defaults", Shortcut.None, MenuFlag.MenuDivider)(_ => defaults.doCallback())
menu.add("&Edit/&Find", Shortcut.Command | 'f')(_ => search.takeFocus())
```

![Step 6](../screenshots/learn_addressbook_step6.png)

- **The path is the menu structure**: `"&File/&Save"` is the item Save in the menu File, made on
  first use.
- **`Shortcut.Command | 's'`** is Cmd-S on macOS and Ctrl-S elsewhere.
- `MenuFlag.MenuDivider` draws a line under the item.
- `window.doCallback()` runs the window's callback as the close button would, so Quit asks too.
- On macOS, `SysMenuBar` instead of `MenuBar` puts the menus in the screen's menu bar. See
  [Menus](tutorial-menus.md).

## Step 7: keeping the contacts in a file

FLTK's `Preferences` reads and writes a small text file of groups and entries. One group per
contact is enough:

<!-- snippet: ../../examples/learn/src/main/scala/addressbook/step7/Store.scala -->
```scala
package addressbook.step7

import fltk.*

/** The contacts on disk, in an FLTK preferences file: `dir/contacts.prefs`,
  * a text file with one group per contact. Each call opens the file and
  * closes it again, and closing is what writes it.
  */
final class Store(dir: String):
  val file = java.io.File(dir, "contacts.prefs")

  private def open() = Preferences.fromPath(dir, "scala-native-fltk", "contacts")

  def load(): Vector[Contact] =
    val prefs = open()
    try
      (0 until prefs.groupCount).toVector.map { i =>
        val g = prefs.group(i)
        Contact(g.getString("name", ""), g.getString("surname", ""), g.getString("email", ""),
          g.getString("phone", ""), g.getString("birthday", ""), g.getInt("favourite", 0) == 1,
          g.getString("category", "Friends"))
      }
    finally prefs.close()

  def save(contacts: Vector[Contact]): Unit =
    val prefs = open()
    try
      prefs.deleteAllGroups()
      for (c, i) <- contacts.zipWithIndex do
        val g = prefs.group(f"contact$i%04d") // groups keep the order they're made in
        g.setString("name", c.name)
        g.setString("surname", c.surname)
        g.setString("email", c.email)
        g.setString("phone", c.phone)
        g.setString("birthday", c.birthday)
        g.setInt("favourite", if c.favourite then 1 else 0)
        g.setString("category", c.category)
    finally prefs.close()
```

The address book takes a `Store`, loads from it, and saves to it after every Save and Delete:

<!-- snippet: ../../examples/learn/src/main/scala/addressbook/step7/AddressBook.scala#load -->
```scala
// The examples only when there's no file yet: deleting them all is kept.
var contacts = if store.file.exists then store.load() else AddressBook.examples
```

<!-- snippet: ../../examples/learn/src/main/scala/addressbook/step7/AddressBook.scala#main -->
```scala
def main(args: Array[String]): Unit =
  // In the temp directory, to keep the tutorial tidy; a real program would
  // use Preferences(PrefsRoot.User, vendor, application).userdataPath.
  val dir = java.io.File(System.getProperty("java.io.tmpdir"), "scala-native-fltk-address-book")
  dir.mkdirs()
  AddressBook(Store(dir.getPath)).window.show()
  App.run()
```

![Step 7](../screenshots/learn_addressbook_step7.png)

- **Closing the `Preferences` writes the file.** cfltk has no function for FLTK's `flush`, so
  every load and save opens the file and closes it, in a `try`/`finally`.
- **Groups keep the order they're made in**, and `group(i)` reads them back in that order. The
  names (`contact0000`, …) only need to be distinct.
- **The store is a constructor parameter.** `main` picks a directory in the temp directory, and the
  check gives each run its own empty one.
- The example contacts appear only when there's no file yet. Deleting every contact leaves an
  empty file, which loads as an empty book.

## Step 8: a sortable table

The `HoldBrowser` becomes a `TableRow`: columns, a header, and whole-row selection. Clicking a
header sorts by that column. Clicking it again reverses the order, and a triangle shows which
column and which way:

<!-- snippet: ../../examples/learn/src/main/scala/addressbook/step8/AddressBook.scala#table -->
```scala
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
```

![Step 8](../screenshots/learn_addressbook_step8.png)

- **A table stores no text.** `rows` says how many rows there are, and `drawCell` draws each cell
  from `shown` when asked. Re-sorting is computing `shown` again and calling `redraw()`, and the
  list has no lines that could be freed under a callback.
- **The table's callback runs on a click**, and `callbackContext`, `callbackRow` and `callbackCol`
  say where: a header or a cell.
- **FLTK selects the clicked row after the callback.** When the question is cancelled, the clicked
  row would end up selected while the form still holds the old contact. `App.execute` puts the
  selection right once FLTK is done.
- Sorting by a column, then by title, keeps the order stable when two contacts share a category.

### Things to try

- Undo for deletions: the contacts are an immutable `Vector`, so keep the previous one.
- A favourites-only filter: a `CheckButton` next to the search field, and one more condition in
  `fillList`.
- The same program in the fp layer, with a model, messages and an `update` function: see
  [The fp layer](tutorial-fp.md).
