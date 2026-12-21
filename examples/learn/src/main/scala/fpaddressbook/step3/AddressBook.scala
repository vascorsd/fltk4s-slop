// The address book in the fp layer, step 3 of the scala-native-fltk tutorial (docs/manual/tutorial-mvu.md). CC0-1.0: copy freely.

package fpaddressbook.step3

import cats.effect.{Deferred, IO, Ref, Resource}
import cats.syntax.all.*
import fs2.Stream
import fs2.concurrent.SignallingRef

import fltk.{MenuFlag, Shortcut}
import fltk.effect.*

/** Step 3: the contacts are kept in a file, written in the background: the
  * window never waits for the disk.
  */
object AddressBook extends FltkApp.Simple:
  /** The core widgets, made by `build` on the GUI thread. */
  final case class Widgets(menu: fltk.MenuBar, search: fltk.Input, list: fltk.HoldBrowser, add: fltk.Button,
      delete: fltk.Button, inputs: Map[Field, fltk.Input], favourite: fltk.CheckButton, category: fltk.Choice,
      status: fltk.Frame, defaults: fltk.Button, reset: fltk.Button, save: fltk.ReturnButton)

  /** Their effect handles. `wrap` needs the GUI thread too. */
  final case class Form(core: Widgets, menu: Widget[fltk.MenuBar], search: Input, list: Widget[fltk.HoldBrowser],
      add: Button, delete: Button, inputs: Map[Field, Input], favourite: Widget[fltk.CheckButton],
      category: Widget[fltk.Choice], defaults: Button, reset: Button, save: Widget[fltk.ReturnButton])

  final case class Ui(window: Window, form: Form, loop: Loop[Model], done: Deferred[IO, Unit])

  /** The layout of the core tutorial's step 6, as core code. */
  def build(gui: Gui, window: fltk.Window): Form =
    window.begin()
    val menu = fltk.MenuBar(0, 0, 700, 25)
    val tile = fltk.Tile(0, 25, 700, 390)
    val left = fltk.Flex(0, 25, 250, 390).column()
    left.setMargin(10)
    val caption = fltk.Frame()
    caption.label = "Search"
    caption.align = fltk.Align.Left | fltk.Align.Inside
    left.fixed(caption, 20)
    val search = fltk.Input()
    search.when = fltk.CallbackTrigger.Changed
    left.fixed(search, 28)
    val list        = fltk.HoldBrowser()
    val listButtons = fltk.Flex.row()
    val add    = fltk.Button(); add.label = "New"
    val delete = fltk.Button(); delete.label = "Delete"
    listButtons.end()
    left.fixed(listButtons, 30)
    left.end()

    val grid = fltk.Grid(250, 25, 450, 390)
    grid.setLayout(rows = 9, cols = 2, margin = 10, gap = 6)
    def row[W <: fltk.Widget](r: Int, caption: String, field: W): W =
      val label = fltk.Frame()
      label.label = caption
      label.align = fltk.Align.Right | fltk.Align.Inside
      grid.setWidget(label, r, 0)
      grid.setWidget(field, r, 1)
      grid.setRowHeight(r, 28)
      grid.setRowWeight(r, 0)
      field
    val captions = List("Name", "Surname", "E-mail", "Phone", "Birthday")
    val inputs   = Field.values.toList.zip(captions).zipWithIndex.map { case ((f, c), r) => f -> row(r, c, fltk.Input()) }.toMap
    for i <- inputs.values do i.when = fltk.CallbackTrigger.Changed
    inputs(Field.Birthday).tooltip = "Year-month-day, like 1990-12-31"
    val favourite = row(5, "", fltk.CheckButton())
    favourite.label = "Favourite"
    val category = row(6, "Category", fltk.Choice())
    category.addChoice(Contact.categories.mkString("|"))
    val status = fltk.Frame()
    status.align = fltk.Align.Left | fltk.Align.Inside | fltk.Align.Wrap
    status.labelColor = fltk.Color.DarkRed
    grid.setWidget(status, 7 to 7, 0 to 1)
    val buttons = fltk.Flex.row()
    fltk.Frame()
    val defaults = fltk.Button(); defaults.label = "Defaults"
    val reset    = fltk.Button(); reset.label = "Reset"
    val save     = fltk.ReturnButton(); save.label = "Save"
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
    val w = Widgets(menu, search, list, add, delete, inputs, favourite, category, status, defaults, reset, save)
    Form(w, gui.wrap(menu), gui.wrap(search), gui.wrap(list), gui.wrap(add), gui.wrap(delete),
      inputs.map((f, i) => f -> gui.wrap(i)), gui.wrap(favourite), gui.wrap(category), gui.wrap(defaults),
      gui.wrap(reset), gui.wrap(save))

  // ANCHOR: menu
  /** The menu bar's items: each is the message it sends. */
  val menuItems = List(
    MenuEntry("&File/&New", Msg.New, Shortcut.Command | 'n'),
    MenuEntry("&File/&Save", Msg.Save, Shortcut.Command | 's'),
    MenuEntry("&File/&Delete", Msg.Delete, flag = MenuFlag.MenuDivider),
    MenuEntry("&File/&Quit", Msg.Close, Shortcut.Command | 'q'),
    MenuEntry("&Edit/&Reset", Msg.Reset),
    MenuEntry("&Edit/&Defaults", Msg.Defaults, flag = MenuFlag.MenuDivider),
    MenuEntry("&Edit/&Find", Msg.Find, Shortcut.Command | 'f'),
  )
  // ANCHOR_END: menu

  /** Every message the widgets send, as one stream. */
  def messages(window: Window, f: Form): Resource[IO, Stream[IO, Msg]] =
    for
      edits   <- f.inputs.toList.traverse((field, i) => i.subscribeCallbacks(i => Msg.Edited(field, i.value)))
      favs    <- f.favourite.subscribeCallbacks(b => Msg.Favourite(b.isChecked))
      cats    <- f.category.subscribeCallbacks(c => Msg.Category(c.choice.getOrElse("")))
      search  <- f.search.subscribeCallbacks(i => Msg.Search(i.value))
      list    <- f.list.subscribeCallbacks(l => Msg.Open(l.value))
      buttons <- List(f.add -> Msg.New, f.delete -> Msg.Delete, f.defaults -> Msg.Defaults, f.reset -> Msg.Reset)
                   .traverse((b, m) => b.subscribeCallbacks(_ => m))
      saves   <- f.save.subscribeCallbacks(_ => Msg.Save)
      menu    <- f.menu.subscribeItems(menuItems)
      close   <- window.subscribeCallbacks(_ => Msg.Close) // the close button and Esc
    yield Stream.emits(edits ++ buttons ++ List(favs, cats, search, list, saves, menu, close)).parJoinUnbounded

  // ANCHOR: saver
  /** Writes the contacts given to it, in the background, one write at a
    * time. While a write is under way, newer contacts replace each other:
    * only the latest is written next. `written` hears of each write.
    * Releasing it writes what's still unwritten, and waits for that.
    */
  def saver(store: Store, onDisk: Vector[Contact], written: Vector[Contact] => IO[Unit])
      : Resource[IO, Vector[Contact] => IO[Unit]] =
    for
      latest <- Resource.eval(SignallingRef[IO].of(onDisk))
      disk   <- Resource.eval(Ref[IO].of(onDisk))
      // IO.blocking: on a thread for blocking work, not the GUI's or the compute pool's.
      write   = (cs: Vector[Contact]) => // whether it wrote: not if they're on disk already
                  disk.get.flatMap(d => if cs == d then IO.pure(false) else IO.blocking(store.save(cs)) >> disk.set(cs).as(true))
      // discrete: the latest value, skipping those it had no time for.
      _      <- Resource.make(latest.discrete.evalMap(cs => write(cs).flatMap(written(cs).whenA)).compile.drain.start)(
                  fiber => fiber.cancel >> latest.get.flatMap(write).void) // cancel waits for a write under way
    yield latest.set
  // ANCHOR_END: saver

  // ANCHOR: ui
  def ui(gui: Gui, store: Store): Resource[IO, Ui] =
    for
      // The file is read before the window opens, off the GUI thread.
      onDisk   <- Resource.eval(IO.blocking(Option.when(store.file.exists)(store.load())))
      window   <- gui.window(fltk.Window(700, 415, "Address book"))
      form     <- Resource.eval(window.exec(w => build(gui, w)))
      _        <- Resource.eval(window.show)
      widgets  <- messages(window, form)
      stored   <- Emitter[Msg] // the saver's messages
      done     <- Resource.eval(Deferred[IO, Unit])
      init      = Model(onDisk)
      save     <- saver(store, init.stored, cs => stored.send(Msg.Stored(cs)))
      _        <- Resource.eval(save(init.contacts) >> view(gui, window, form)(None, init))
      loop     <- Loop(init, widgets.merge(stored.stream)) { (m, msg) =>
                    step(gui, form, done)(m, msg).flatTap { next =>
                      save(next.contacts) >> view(gui, window, form)(Some(m), next)
                    }
                  }
    yield Ui(window, form, loop, done)
  // ANCHOR_END: ui

  // ANCHOR: step
  /** The update. Leaving a contact with unsaved changes asks first, and so
    * do New, a click in the list and closing; Find moves the focus. The rest
    * is the pure `update`.
    */
  def step(gui: Gui, form: Form, done: Deferred[IO, Unit])(m: Model, msg: Msg): IO[Model] = msg match
    case Msg.Open(line) =>
      // Which contact was clicked, before asking: saving may reorder the list.
      m.shown.lift(line - 1) match
        case Some(i) if !m.current.contains(i) => leave(gui, m).map(_.fold(m)(_.open(Some(i))))
        case _                                 => IO.pure(m) // the view puts the selection back
    case Msg.New   => leave(gui, m).map(_.fold(m)(_.open(None)))
    case Msg.Close => leave(gui, m).flatMap(_.fold(IO.pure(m))(left => done.complete(()).as(left)))
    case Msg.Find  => form.search.exec(_.takeFocus()).as(m)
    case other     => IO.pure(update(m, other))

  /** The model to leave from, or None to stay: nothing is unsaved, or the
    * user discards or saves. Closing the question is Cancel.
    */
  def leave(gui: Gui, m: Model): IO[Option[Model]] =
    if !m.dirty then IO.pure(Some(m))
    else gui.choice2(s"Save the changes to ${m.form.title}?", "Cancel", "Discard", "Save").map {
      case Some(1) => Some(m)                                       // Discard
      case Some(2) => Option.when(m.form.problems.isEmpty)(m.save)  // Save, if it can be saved
      case _       => None
    }
  // ANCHOR_END: step

  val Wrong = fltk.Color.rgb(255, 215, 215)

  // ANCHOR: view
  /** The view. The inputs are written only when a message changed their
    * text (as in step 1). The list's selection is synced on every view, so a
    * refused click is put back: the model didn't change, the list did. The
    * worst that can do is undo a click whose message is still queued, for
    * a moment, until that message is handled: the message has the line.
    */
  def view(gui: Gui, window: Window, form: Form)(prev: Option[Model], m: Model): IO[Unit] =
    val w = form.core
    val fields = Field.values.toList.map(f => form.inputs(f).syncValue(prev, m)(_.form.get(f)))
    View(gui)(fields ++ List(
      form.search.syncValue(prev, m)(_.search),
      View.field(prev, m)(m => m.shown.map(m.contacts(_).title)) { titles =>
        w.list.clear()
        titles.foreach(w.list.add)
      },
      Writes { // after the lines: refilling them clears the selection
        if w.list.value != m.line then
          if m.line > 0 then w.list.select(m.line) else w.list.deselect(w.list.value)
      },
      View.field(prev, m)(_.form.favourite)(on => w.favourite.setChecked(on)),
      View.field(prev, m)(_.form.category)(c => w.category.value = Contact.categories.indexOf(c)),
      View.field(prev, m)(_.form.problems) { problems =>
        for (f, i) <- w.inputs do
          val wrong = problems.contains(f) || (f == Field.Surname && problems.contains(Field.Name))
          i.color = if wrong then Wrong else fltk.Color.Background2
          i.redraw()
        w.status.label = fltk.Labels.escape(problems.values.toList.sorted.mkString("\n"))
      },
      View.field(prev, m)(m => (m.dirty, m.form.problems.isEmpty, m.current.isDefined)) { (dirty, ok, exists) =>
        w.save.active = dirty && ok
        w.reset.active = dirty
        w.delete.active = exists
      },
      View.field(prev, m)(m => (m.current.fold("New contact")(_ => m.saved.title), m.dirty, m.unstored)) {
        (title, dirty, unstored) =>
          window.core.label = s"$title - Address book${if dirty then " *" else ""}${if unstored then " (saving)" else ""}"
      },
    )*)
  // ANCHOR_END: view

  // ANCHOR: main
  def run(gui: Gui): IO[Unit] =
    // In the temp directory, to keep the tutorial tidy; a real program would
    // use Preferences(PrefsRoot.User, vendor, application).userdataPath.
    val dir = IO.blocking {
      val d = java.io.File(System.getProperty("java.io.tmpdir"), "scala-native-fltk-fp-address-book")
      d.mkdirs()
      d.getPath
    }
    dir.flatMap(d => ui(gui, Store(d)).use(ui => IO.race(ui.done.get, ui.loop.failed).void))
  // ANCHOR_END: main
