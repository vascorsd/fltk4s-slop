package learn.addressbook

import fltk.*
import harness.Find
import _root_.addressbook.{step1, step2, step3, step4, step5}

/** Helpers shared by the address book steps' checks. */
private object Form:
  /** Presses the button labelled `label` in the question dialog that the
    * next call opens: a timer runs inside the dialog's own event loop.
    */
  def answer(label: String): Unit =
    App.addTimeout(0.3) { _ =>
      // Any widget: the default answer is a ReturnButton. The newest window
      // comes first, so the dialog's "Save" is found before the form's.
      Find.labelled[Widget](label).doCallback()
    }

  /** The contacts' fields that steps 2 to 8 share. */
  def type_(input: Input, text: String): Unit = Find.enter(input, text)

/** Address book, step 1: the form alone. */
object Step1 extends harness.Example:
  def source = harness.Source.tutorial("addressbook/step1", "Address book, step 1: the form, in a Grid")
  def run(): Unit = step1.AddressBook.main(Array.empty)

  override def selfTest(): Unit =
    val inputs = Find.all[Input]
    assert(inputs.size == 5, s"${inputs.size} inputs")
    assert(Find.all[Choice].head.choice.contains("Friends"), "category")
    val window = Find.all[Window].head
    val w0     = inputs.head.w
    window.resize(window.x, window.y, 600, 400)
    assert(inputs.head.w == w0 + 180, s"the field grew from $w0 to ${inputs.head.w}, not by 180")
    assert(inputs.head.h == 28, s"the field's height changed to ${inputs.head.h}")
    window.resize(window.x, window.y, 420, 290)

/** Address book, step 2: the form shows and reads a Contact. */
object Step2 extends harness.Example:
  def source = harness.Source.tutorial("addressbook/step2", "Address book, step 2: a Contact in the form, and back")
  private var app: step2.AddressBook = null
  def run(): Unit = { app = step2.AddressBook(); app.window.show(); App.run() }

  override def selfTest(): Unit =
    assert(app.read == app.saved, s"read ${app.read}, shown ${app.saved}")
    assert(app.window.label == "Doe, Jane - Address book", app.window.label)
    Form.type_(app.name, "Janet")
    assert(app.window.label.endsWith(" *"), s"no * after a change: ${app.window.label}")
    Form.type_(app.name, "Jane")
    assert(!app.window.label.endsWith(" *"), "a * with nothing changed")
    app.favourite.setChecked(false); app.favourite.doCallback()
    app.save.doCallback()
    assert(!app.saved.favourite && !app.window.label.endsWith(" *"), "save")
    app.defaults.doCallback()
    assert(app.read == step2.Contact() && app.window.label.endsWith(" *"), s"defaults ${app.read}")
    app.reset.doCallback()
    assert(app.read == app.saved, "reset")

/** Address book, step 3: validation. */
object Step3 extends harness.Example:
  def source = harness.Source.tutorial("addressbook/step3", "Address book, step 3: checking the fields as they're typed")
  private var app: step3.AddressBook = null
  def run(): Unit = { app = step3.AddressBook(); app.window.show(); App.run() }

  override def selfTest(): Unit =
    import step3.Contact
    val wrong = List(Contact(), Contact("a", email = "x@y"), Contact("a", phone = "12a"), Contact("a", birthday = "2001-02-29"),
      Contact("a", birthday = "2999-01-01"), Contact("a", birthday = "1-2-3"))
    for (c, key) <- wrong.zip(List("name", "email", "phone", "birthday", "birthday", "birthday")) do
      assert(c.problems.keySet == Set(key), s"$c: ${c.problems}")
    val right = List(Contact(surname = "b"), Contact("a", email = "a.b@c.org", phone = "+1 (555) 01-00", birthday = "2000-02-29"))
    for c <- right do assert(c.problems.isEmpty, s"$c: ${c.problems}")

    assert(!app.save.active && !app.reset.active, "Save or Reset active with nothing changed")
    Form.type_(app.email, "jane@")
    assert(app.email.color == app.Wrong && app.status.label.contains("e-mail") && !app.save.active,
      s"a wrong e-mail: colour ${app.email.color}, status '${app.status.label}', save ${app.save.active}")
    assert(app.reset.active, "Reset inactive after a change")
    Form.type_(app.email, "jane@example.com")
    assert(app.email.color == Color.Background2 && app.status.label == "" && app.save.active, "fixed e-mail")
    app.save.doCallback()
    assert(app.saved.email == "jane@example.com" && !app.save.active, "save")
    Form.type_(app.email, "jane@example") // for the screenshot: a field in red
    assert(Find.drawnTexts(app.status) == List("An e-mail looks like jane@example.org."), Find.drawnTexts(app.status))

/** Address book, step 4: the list, the search field, the Tile. */
object Step4 extends harness.Example:
  def source = harness.Source.tutorial("addressbook/step4", "Address book, step 4: a list of contacts and a search field")
  private var app: step4.AddressBook = null
  def run(): Unit = { app = step4.AddressBook(); app.window.show(); App.run() }

  private def lines = (1 to app.list.size).flatMap(app.list.text).mkString("|")

  override def selfTest(): Unit =
    assert(lines == "Doe, Jane|Silva, Ana|Smith, John", lines)
    assert(app.list.value == 1 && app.name.value == "Jane", s"selected ${app.list.value}")
    app.list.select(3); app.list.doCallback()
    assert(app.name.value == "John" && app.window.label.startsWith("Smith, John"), app.window.label)
    Form.type_(app.search, "s")
    assert(lines == "Silva, Ana|Smith, John" && app.list.value == 2, s"search: $lines, selected ${app.list.value}")
    Form.type_(app.search, "")
    // New, then Save adds it, in order.
    app.add.doCallback()
    assert(app.read == step4.Contact() && app.list.value == 0 && !app.delete.active, "new")
    Form.type_(app.name, "Bea"); Form.type_(app.surname, "Brown")
    app.save.doCallback()
    assert(lines == "Brown, Bea|Doe, Jane|Silva, Ana|Smith, John" && app.list.value == 1, s"saved: $lines")
    app.delete.doCallback()
    assert(lines == "Doe, Jane|Silva, Ana|Smith, John" && app.current.isEmpty, s"deleted: $lines")
    // The Tile's border moves both sides.
    val w0 = app.list.w
    app.tile.moveIntersection(250, 100, 300, 100)
    assert(app.list.w == w0 + 50 && app.grid.x == 300 && app.grid.w == 400, s"list ${app.list.w}, form at ${app.grid.x}")

/** Address book, step 5: asking before leaving unsaved changes. Answers the
  * real question dialogs, by pressing their buttons from a timer.
  */
object Step5 extends harness.Example:
  def source = harness.Source.tutorial("addressbook/step5", "Address book, step 5: asking before unsaved changes are lost")
  private var app: step5.AddressBook = null
  def run(): Unit = { app = step5.AddressBook(); app.window.show(); App.run() }
  override def minSmokeSeconds = 3.0

  override def selfTest(): Unit =
    // Nothing changed: no question.
    app.list.select(2); app.list.doCallback()
    assert(app.name.value == "Ana", "opening with nothing changed")
    // Cancel: stays, the list goes back to the contact in the form.
    Form.type_(app.name, "Anna")
    Form.answer("Cancel")
    app.list.select(3); app.list.doCallback()
    assert(app.name.value == "Anna" && app.list.value == 2, s"cancel: ${app.name.value}, line ${app.list.value}")
    // Discard: goes, and the change is gone.
    Form.answer("Discard")
    app.add.doCallback()
    assert(app.current.isEmpty && app.contacts.exists(_.name == "Ana"), "discard")
    // Save, with a wrong field: stays.
    Form.type_(app.email, "nope")
    Form.answer("Save")
    app.list.select(1); app.list.doCallback()
    assert(app.current.isEmpty && app.email.value == "nope", "a wrong form was left")
    // Save: saves, then goes.
    Form.type_(app.email, ""); Form.type_(app.surname, "Brown")
    Form.answer("Save")
    app.list.select(3); app.list.doCallback()
    // Line 3 when it was clicked: the list changed when the new contact was saved.
    assert(app.contacts.exists(_.surname == "Brown") && app.name.value == "John", s"save: ${app.name.value}, ${app.contacts.map(_.title)}")

/** Address book, step 6: the menu bar. */
object Step6 extends harness.Example:
  def source = harness.Source.tutorial("addressbook/step6", "Address book, step 6: a menu bar with shortcuts")
  private var app: _root_.addressbook.step6.AddressBook = null
  def run(): Unit = { app = _root_.addressbook.step6.AddressBook(); app.window.show(); App.run() }

  override def selfTest(): Unit =
    val menu = app.menu
    for path <- List("&File/&New", "&File/&Save", "&File/&Delete", "&File/&Quit", "&Edit/&Reset", "&Edit/&Defaults", "&Edit/&Find") do
      assert(menu.findItem(path).isDefined, s"no menu item $path")
    Find.pickMenuItem(menu, "&File/&New")
    assert(app.current.isEmpty, "File/New")
    Form.type_(app.name, "Bea")
    Find.pickMenuItem(menu, "&File/&Save")
    assert(app.contacts.exists(_.name == "Bea") && app.current.isDefined, "File/Save")
    Find.pickMenuItem(menu, "&Edit/&Defaults")
    assert(app.read == _root_.addressbook.step6.Contact(), "Edit/Defaults")
    Find.pickMenuItem(menu, "&Edit/&Reset")
    assert(app.read.name == "Bea", "Edit/Reset")
    Find.pickMenuItem(menu, "&Edit/&Find")
    assert(app.search.hasFocus, "Edit/Find didn't focus the search field (another program in front?)")
    // Quit with unsaved changes asks; Cancel keeps the window.
    Form.type_(app.name, "Beatrice")
    Form.answer("Cancel")
    Find.pickMenuItem(menu, "&File/&Quit")
    assert(app.window.visible, "File/Quit closed the window without asking")

/** Address book, step 7: the contacts are kept in a preferences file. */
object Step7 extends harness.Example:
  import _root_.addressbook.step7
  def source = harness.Source.tutorial("addressbook/step7", "Address book, step 7: keeping the contacts in a file")
  private val dir = java.nio.file.Files.createTempDirectory("fltk-address-book").toFile
  private var app: step7.AddressBook = null
  def run(): Unit = { app = step7.AddressBook(step7.Store(dir.getPath)); app.window.show(); App.run() }

  override def selfTest(): Unit =
    try
      val store = step7.Store(dir.getPath)
      assert(!store.file.exists && app.contacts == step7.AddressBook.examples, "no file: the examples")
      app.add.doCallback()
      Form.type_(app.name, "Bea"); Form.type_(app.surname, "Brown"); Form.type_(app.birthday, "2000-02-29")
      app.favourite.setChecked(true); app.favourite.doCallback()
      app.save.doCallback()
      assert(store.file.exists, s"no ${store.file.getName} after Save")
      val text = String(java.nio.file.Files.readAllBytes(store.file.toPath), "UTF-8")
      assert(text.contains("surname:Brown") && text.contains("birthday:2000-02-29"), s"the file holds:\n$text")
      assert(store.load() == app.contacts, s"loaded ${store.load()}")
      assert(store.load().last == step7.Contact("Bea", "Brown", birthday = "2000-02-29", favourite = true), "Bea")
      // Deleting all of them is kept too: an empty file, not the examples.
      while app.contacts.nonEmpty do { app.open(Some(0)); app.delete.doCallback() }
      assert(store.file.exists && store.load().isEmpty, "deleting all")
      val again = step7.AddressBook(store)
      assert(again.contacts.isEmpty, "a second address book didn't start empty")
      again.window.delete()
    finally
      dir.listFiles().foreach(_.delete())
      dir.delete()

/** Address book, step 8: a sortable table. */
object Step8 extends harness.Example:
  import _root_.addressbook.step8
  def source = harness.Source.tutorial("addressbook/step8", "Address book, step 8: a table sorted by any column")
  private val dir = java.nio.file.Files.createTempDirectory("fltk-address-book").toFile
  private var app: step8.AddressBook = null
  def run(): Unit = { app = step8.AddressBook(step8.Store(dir.getPath)); app.window.show(); App.run() }
  override def finalCheck(): Unit = { dir.listFiles().foreach(_.delete()); dir.delete() }

  private def column(c: Int) = app.shown.map(i => app.cell(app.contacts(i), c)).mkString(",")

  override def selfTest(): Unit =
    assert(app.list.rows == 3 && column(0) == "Doe,Silva,Smith", s"rows ${app.list.rows}: ${column(0)}")
    assert(app.list.rowSelected(0) && !app.list.rowSelected(1), "the first contact isn't selected")
    app.sortBy(0)
    assert(column(0) == "Smith,Silva,Doe" && app.list.rowSelected(2), s"reversed: ${column(0)}")
    app.sortBy(2)
    assert(column(2) == "Family,Friends,Work", s"by category: ${column(2)}")
    app.clickRow(2)
    assert(app.name.value == "John", s"row 2 opened ${app.name.value}")
    Form.type_(app.search, "s")
    assert(app.list.rows == 2 && column(0) == "Silva,Smith", s"search: ${column(0)}")
    Form.type_(app.search, "")
    val texts = Find.drawnTexts(app.list)
    assert(Seq("Surname", "Category ▲", "Silva", "Ana", "Work").forall(texts.contains), s"the table draws $texts")
