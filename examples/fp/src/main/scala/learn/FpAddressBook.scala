// Checks of the fp tutorial programs in examples/learn (docs/manual/tutorial-mvu.md). CC0-1.0.

package learn

import cats.effect.{IO, Resource}
import cats.syntax.all.*
import scala.concurrent.duration.*

import fltk.effect.*
import harness.Check
import _root_.fpaddressbook.{step1, step2, step3}

/** Typing and picking, from outside, for the address book checks. */
object Typing:
  /** Types `text` at the end of `input`: an edit FLTK can undo, which calls
    * the input's callback as a keystroke does (it's `when = Changed`).
    */
  def typeAtEnd(input: Input, text: String): IO[Unit] =
    input.exec { i => i.position = i.value.length; i.insert(text) }

  /** Replaces the text of `input`, as selecting it all and typing would. */
  def replace(input: Input, text: String): IO[Unit] =
    input.exec { i => i.position = 0; i.mark = i.value.length; i.insert(text) }

  /** Whether `input` can undo its last edit; undoes it to find out. */
  def undoes(input: Input): IO[Boolean] = input.exec(_.undo())

/** The address book in fp, step 1: the form as model / update / view. */
object FpAddressBook1 extends harness.FpExample:
  def name    = "learn/fpaddressbook/step1"
  def mirrors = None
  type Ui = step1.AddressBook.Ui
  def ui(gui: Gui) = step1.AddressBook.ui(gui)
  def awaitDone(ui: Ui) = IO.race(ui.window.closeRequested, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import step1.*
    import ui.*
    val email = form.inputs(Field.Email)
    def state = gui.exec((window.core.label, form.save.core.active, form.reset.core.active,
      email.core.color, form.widgets.status.label))
    for
      s <- state
      _ <- Check(s == ("Doe, Jane - Address book", false, false, fltk.Color.Background2, ""), s"at the start: $s")
      // A keystroke is a message; the view colours the field and explains.
      _ <- mvu.after(Typing.replace(email, "jdoe"))
      s <- state
      // The status is a label: its "@" is escaped, or it would start a symbol.
      _ <- Check(s == ("Doe, Jane - Address book *", false, true, AddressBook.Wrong,
             fltk.Labels.escape("An e-mail looks like jane@example.org.")), s"a wrong e-mail: $s")
      // Each keystroke is a message, and the view doesn't write the field
      // back: it keeps its cursor and undo.
      m <- mvu.after(Typing.typeAtEnd(email, "@example.org"))
      p <- email.exec(_.position)
      _ <- Check(m.form.email == "jdoe@example.org" && p == "jdoe@example.org".length, s"typed: $m, cursor $p")
      s <- state
      _ <- Check(s._2 && s._4 == fltk.Color.Background2 && s._5 == "", s"a right e-mail: $s")
      // Undo is an edit too: a message. FLTK undoes typing at one place in
      // one step, so it goes back to before "jdoe". Had the view written the
      // field, there would be nothing to undo, and no message.
      u <- mvu.after(Typing.undoes(email).flatMap(ok => Check(ok, "nothing to undo")))
      _ <- Check(u.form.email == "jane@example.org", s"undo: ${u.form.email}")
      // Save, then Defaults: an empty form, which can't be saved.
      _ <- mvu.after(Typing.replace(email, "jdoe@example.org"))
      m <- mvu.after(form.save.click)
      _ <- Check(m.saved.email == "jdoe@example.org" && !m.dirty, s"saved: $m")
      m <- mvu.after(form.defaults.click)
      n <- form.inputs(Field.Name).exec(_.value)
      s <- state
      _ <- Check(m.form == Contact() && n == "" && !s._2 && s._5 == "A name or a surname is needed.", s"defaults: $s")
      m <- mvu.after(form.reset.click)
      n <- form.inputs(Field.Name).exec(_.value)
      _ <- Check(m.form == m.saved && n == "Jane", s"reset: $n")
    yield ()

/** The address book in fp, step 2: the list, the search, the menu, and the
  * question before leaving unsaved changes. Answers the real dialogs.
  */
object FpAddressBook2 extends harness.FpExample:
  def name    = "learn/fpaddressbook/step2"
  def mirrors = None
  type Ui = step2.AddressBook.Ui
  def ui(gui: Gui) = step2.AddressBook.ui(gui, step2.Model.examples)
  def awaitDone(ui: Ui) = IO.race(ui.done.get, ui.loop.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import step2.*
    import ui.*
    def lines = form.list.exec(l => ((1 to l.size).map(l.text(_).getOrElse("")).toList, l.value))
    def click(line: Int) = form.list.exec { l => l.select(line); l.doCallback() }
    def pick(path: String) = form.menu.exec(m => m.findItem(path).get.doCallback(m))
    val name = form.inputs(Field.Name)
    for
      l <- lines
      _ <- Check(l == (List("Doe, Jane", "Silva, Ana", "Smith, John"), 1), s"the list: $l")
      // A click opens a contact; nothing is unsaved, so no question.
      m <- loop.after(click(3))
      n <- name.exec(_.value)
      _ <- Check(m.current.contains(1) && n == "John", s"opened: $m")
      // An edit, then a click elsewhere: Cancel stays, and the list shows
      // the contact still in the form again.
      _ <- loop.after(Typing.typeAtEnd(name, "ny"))
      _ <- Tutorial.answer(gui, "Cancel")
      m <- loop.after(click(1))
      l <- lines
      _ <- Check(m.current.contains(1) && m.form.name == "Johnny" && l._2 == 3, s"Cancel: $l / $m")
      // Save: saved, then opened. The list is refilled with the new title.
      _ <- Tutorial.answer(gui, "Save")
      m <- loop.after(click(2))
      l <- lines
      _ <- Check(m.contacts(1).name == "Johnny" && m.current.contains(2) && l == (
             List("Doe, Jane", "Silva, Ana", "Smith, Johnny"), 2), s"Save: $l / $m")
      // The search filters the list; the contact in the form isn't shown.
      _ <- loop.after(Typing.typeAtEnd(form.search, "smi"))
      l <- lines
      _ <- Check(l == (List("Smith, Johnny"), 0), s"search: $l")
      _ <- loop.after(Typing.replace(form.search, ""))
      // The menu's items are messages: New, Discard.
      _ <- loop.after(Typing.typeAtEnd(name, "x"))
      _ <- Tutorial.answer(gui, "Discard")
      m <- loop.after(pick("&File/&New"))
      t <- window.exec(_.label)
      _ <- Check(m.current.isEmpty && m.form == Contact() && m.contacts(2).name == "Ana" && t == "New contact - Address book",
             s"New: $t / $m")
      // Delete is inactive for a new contact; open one and delete it.
      a <- form.delete.exec(_.active)
      _ <- loop.after(click(1))
      m <- loop.after(pick("&File/&Delete"))
      l <- lines
      _ <- Check(!a && m.contacts.map(_.name) == Vector("Johnny", "Ana") && l == (List("Silva, Ana", "Smith, Johnny"), 0),
             s"Delete: $l")
      // Find moves the focus to the search field.
      _ <- loop.after(pick("&Edit/&Find"))
      f <- form.search.exec(fltk.App.focus.contains(_))
      _ <- Check(f, "Find didn't focus the search field")
      // Closing with nothing unsaved ends the program.
      _ <- loop.after(window.trigger)
      d <- done.tryGet
      _ <- Check(d.isDefined, "Close didn't end the program")
    yield ()

/** The address book in fp, step 3: the contacts in a file, written in the
  * background. In a temp directory of its own.
  */
object FpAddressBook3 extends harness.FpExample:
  def name    = "learn/fpaddressbook/step3"
  def mirrors = None
  /** The program's UI, and its store, in a temp directory deleted afterwards. */
  type Ui = (step3.AddressBook.Ui, step3.Store)
  def ui(gui: Gui) =
    tempDir.flatMap { dir =>
      val store = step3.Store(dir.getPath)
      step3.AddressBook.ui(gui, store).map((_, store))
    }
  def awaitDone(ui: Ui) = IO.race(ui._1.done.get, ui._1.loop.failed).void

  def tempDir: Resource[IO, java.io.File] =
    Resource.make(IO.blocking(java.nio.file.Files.createTempDirectory("fp-address-book").toFile))(dir =>
      IO.blocking { Option(dir.listFiles()).foreach(_.foreach(_.delete())); dir.delete(); () })

  def selfTest(gui: Gui, both: Ui): IO[Unit] =
    import step3.*
    val (ui, store) = both
    import ui.*
    def stored: IO[Model] = Check.eventually(loop.state.flatTap(m => Check(!m.unstored, s"not on disk yet: $m")), 5.seconds)
    def title = window.exec(_.label)
    val phone = form.inputs(Field.Phone)
    for
      // No file: the examples, written at once.
      _ <- stored
      _ <- Check(store.load() == Model.examples, s"the examples on disk: ${store.load()}")
      // An edit doesn't reach the disk; a save does, and the title says so
      // until it's written.
      m <- loop.after(Typing.replace(phone, "+1 555 0199"))
      _ <- IO.println(s"DEBUG after replace: $m")
      _ <- Check(!m.unstored && store.load().head.phone == "+1 555 0100", s"an edit was stored: $m")
      m <- loop.after(form.save.click)
      _ <- stored
      t <- title
      _ <- Check(store.load().head.phone == "+1 555 0199" && t == "Doe, Jane - Address book", s"on disk: $t, ${store.load().head}")
      // The view of a message that doesn't change the name (the saver's)
      // leaves the field alone, though it holds text the model hasn't got
      // yet: keystrokes whose message is still queued.
      m <- loop.state
      n <- form.inputs(Field.Name).exec { i => i.value = "Typed"; i.value } // value =: no callback, no message
      _ <- AddressBook.view(gui, window, form)(Some(m), m.copy(stored = Vector.empty))
      n <- form.inputs(Field.Name).exec(_.value)
      _ <- Check(n == "Typed", s"the view overwrote a field: $n")
      _ <- AddressBook.view(gui, window, form)(None, m) // the first view writes everything: back to the model
      // The saver alone: releasing it writes what's still unwritten.
      _ <- tempDir.use { d =>
             val other = Store(d.getPath)
             val ana   = Model.examples.drop(2)
             for
               _ <- AddressBook.saver(other, Vector.empty, _ => IO.unit).use(save => save(Model.examples) >> save(ana))
               _ <- Check(other.load() == ana, s"after release: ${other.load()}")
             yield ()
           }
    yield ()
