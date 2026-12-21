# Model, update, view: tic-tac-toe and the address book in fp

This chapter writes two programs of the tutorial again with `fltk-effect`:
[tic-tac-toe](tutorial-tictactoe.md) in four steps, then the [address book](tutorial-address-book.md)
in three. Both use one architecture, model / update / view, the one Elm made popular:

```
messages --> update(model, msg) --> model --> view(previous, model) --> widgets
```

- The **model** is everything the window shows, as one immutable value.
- A **message** is something that happened: a click, a keystroke, a timer, a file written.
- The **update** makes the next model from the model and a message. It's a pure function, so a
  test can run a whole game without a window.
- The **view** makes the widgets show the model. It gets the previous model too, so it can leave
  alone what didn't change.

It builds on [The fp layer: IO, Resource, Stream](tutorial-fp.md) and the
[rules of the fp layer](concepts-fp-rules.md). The library part is two small pieces of
`fltk.effect`. `Mvu` and `Loop` run the messages one at a time. `View` collects a view's writes and
runs them in one hop to the GUI thread.

The programs are in `examples/learn/src/main/scala/fptictactoe/` and `fpaddressbook/`, one
directory per step. Each is an `FltkApp`; run one with

```sh
examples/learn/run.sh fptictactoe.step4.TicTacToe
examples/learn/run.sh fpaddressbook.step3.AddressBook
```

`examples/fp/smoke.sh learn/` checks every step (the checks are in
`examples/fp/src/main/scala/learn/`). They use the [test kit](concepts-fp-rules.md#testing-fltk-effect-testkit):
they click the buttons and type through the widgets' API, wait for each message with
`mvu.after(...)`, and answer the real dialogs.

## Tic-tac-toe

### Step 1: model, update, view

The model, the messages and the update are plain Scala: no FLTK, no `IO`.

<!-- snippet: ../../examples/learn/src/main/scala/fptictactoe/step1/Game.scala -->
```scala
package fptictactoe.step1

enum Player:
  case X, O
  def other: Player = if this == X then O else X

/** Nine squares, row by row; `None` is an empty square. */
type Board = Vector[Option[Player]]

object Board:
  val empty: Board = Vector.fill(9)(None)
  val lines: List[List[Int]] = List(
    List(0, 1, 2), List(3, 4, 5), List(6, 7, 8),
    List(0, 3, 6), List(1, 4, 7), List(2, 5, 8),
    List(0, 4, 8), List(2, 4, 6),
  )
  def winningLine(b: Board): Option[List[Int]] =
    lines.find(line => b(line.head).isDefined && line.forall(b(_) == b(line.head)))

/** The model: everything the window shows, as one immutable value. */
final case class Game(board: Board = Board.empty, next: Player = Player.X):
  def winner: Option[Player] = Board.winningLine(board).flatMap(line => board(line.head))
  def over: Boolean          = winner.isDefined || board.forall(_.isDefined)
  def status: String = winner match
    case Some(p)     => s"Winner: $p"
    case None if over => "Draw"
    case None        => s"Next: $next"

/** What can happen: the messages. */
enum Msg:
  case Play(square: Int)
  case NewGame

/** The update: the next model, from the model and a message. Pure: no
  * widgets, no IO, so it can be tested with plain values.
  */
def update(game: Game, msg: Msg): Game = msg match
  case Msg.Play(i) if !game.over && game.board(i).isEmpty =>
    Game(game.board.updated(i, Some(game.next)), game.next.other)
  case Msg.Play(_) => game // an illegal move changes nothing
  case Msg.NewGame => Game()
```

The window is a `Resource`: the widgets, a stream of messages, and the `Mvu` loop. Each square's
clicks are a stream of `Msg.Play(i)`; `parJoinUnbounded` merges the ten streams into one.
`Mvu(init, messages)(update)(view)` shows the first model, then for each message runs `update` and
the view. This first view rewrites every label each time.

<!-- snippet: ../../examples/learn/src/main/scala/fptictactoe/step1/TicTacToe.scala -->
```scala
package fptictactoe.step1

import cats.effect.{IO, Resource}
import cats.syntax.all.*
import fs2.Stream

import fltk.effect.*

/** Step 1: model, update, view. Clicks become messages, `update` makes the
  * next model from each, and `view` shows it.
  */
object TicTacToe extends FltkApp.Simple:
  final case class Ui(window: Window, squares: Vector[Button], status: Frame, newGame: Button, mvu: Mvu[Game])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      window  <- gui.window(300, 370, "Tic-tac-toe")
      // The layout is core code, run on the GUI thread.
      grid    <- window.child { val g = fltk.Grid(0, 0, 300, 300); g.setLayout(3, 3, 10, 5); g }
      squares <- (0 until 9).toVector.traverse { i =>
                   grid.child { val b = fltk.Button(); b.labelSize = 40; grid.core.setWidget(b, i / 3, i % 3); b }
                 }
      status  <- window.frame(10, 300, 180, 30)
      newGame <- window.button(200, 300, 90, 30, "New game")
      _       <- Resource.eval(status.setLabelSize(18) >> window.show)
      // One stream of messages: each square's clicks, and New game's.
      clicks  <- squares.zipWithIndex.traverse((b, i) => b.subscribeCallbacks(_ => Msg.Play(i)))
      fresh   <- newGame.subscribeCallbacks(_ => Msg.NewGame)
      mvu     <- Mvu(Game(), Stream.emits(clicks :+ fresh).parJoinUnbounded)(update)(view(squares, status))
    yield Ui(window, squares, status, newGame, mvu)

  /** The view: makes the widgets show `game`. This first one rewrites them all. */
  def view(squares: Vector[Button], status: Frame)(prev: Option[Game], game: Game): IO[Unit] =
    squares.zip(game.board).traverse_((b, sq) => b.setLabel(sq.fold("")(_.toString))) >>
      status.setLabel(game.status)

  def run(gui: Gui): IO[Unit] =
    ui(gui).use(ui => IO.race(ui.window.closeRequested, ui.mvu.failed).void)
```

`run` waits for the window to be closed, or for the loop to fail: an exception in `update` or in
the view ends the program with that error, rather than leaving a window that no longer answers.

### Step 2: a view that writes only what changed

Writing all nine labels for every click works, but each write is a hop to the GUI thread and a
redraw. `View.field(prev, next)(select)(write)` runs `write` only if `select` gives something new
(always on the first view, when `prev` is `None`), and `View(gui)(writes*)` runs all the writes in
one `gui.exec`, so FLTK never draws half a view. The winning line is coloured now: a square's part of
the model is its mark and whether it's in that line.

<!-- snippet: ../../examples/learn/src/main/scala/fptictactoe/step2/TicTacToe.scala#view -->
```scala
val Winning = fltk.Color.rgb(255, 230, 120)

/** What square `i` shows: its mark, and whether it's in the winning line. */
def square(game: Game, i: Int): (Option[Player], Boolean) =
  (game.board(i), Board.winningLine(game.board).exists(_.contains(i)))

/** The view: each square and the status are written only if their part of
  * the model changed (all of them the first time), all in one `gui.exec`.
  */
def view(gui: Gui, squares: Vector[Button], status: Frame)(prev: Option[Game], game: Game): IO[Unit] =
  val writeSquares = for (b, i) <- squares.zipWithIndex yield
    View.field(prev, game)(square(_, i)) { (mark, winning) =>
      val core = b.core // the fltk.Button: we're on the GUI thread here
      core.label = mark.fold("")(_.toString)
      core.color = if winning then Winning else fltk.Color.Background
      core.redraw()
    }
  View(gui)(writeSquares :+ View.field(prev, game)(_.status)(s => status.core.label = s)*)
```

![Step 2](../screenshots/learn_fptictactoe_step2.png)

Inside `write` the code runs on the GUI thread, so it uses the core widget (`b.core`) directly.

### Step 3: the computer plays O

The computer's move is a message too, `Msg.Computer`, which arrives half a second after X has
played. Messages that don't come from a widget go through an `Emitter`, a stream the program feeds.
A `Supervisor` runs the timers as fibers and cancels them when the window goes.

<!-- snippet: ../../examples/learn/src/main/scala/fptictactoe/step3/TicTacToe.scala#computer -->
```scala
// Messages that don't come from a widget: an Emitter is a stream the
// program feeds. The Supervisor runs the timers as fibers, and cancels
// them when the UI is released.
later   <- Emitter[Msg]
timers  <- Supervisor[IO]
messages = Stream.emits(clicks :+ fresh :+ later.stream).parJoinUnbounded
mvu     <- Mvu(Game(), messages)(update) { (prev, game) =>
             view(gui, squares, status)(prev, game) >> computerTurn(timers, later)(game)
           }
```

The timer is started after the view, not inside the update (which stays pure) and not as a sleep in
the view (which would hold up every message behind it):

<!-- snippet: ../../examples/learn/src/main/scala/fptictactoe/step3/TicTacToe.scala#turn -->
```scala
/** If it's the computer's turn, a message in half a second. Not a sleep in
  * the view: the view would hold up every message behind it.
  */
def computerTurn(timers: Supervisor[IO], later: Emitter[Msg])(game: Game): IO[Unit] =
  if game.next == Player.O && !game.over then timers.supervise(IO.sleep(500.millis) >> later.send(Msg.Computer)).void
  else IO.unit
```

![Step 3](../screenshots/learn_fptictactoe_step3.png)

The update ignores a `Computer` message when it isn't O's turn. That happens when New game was
pressed while the timer ran.

### Step 4: asking before losing a game

New game and closing the window now ask first, if a game is under way. A dialog is an effect, and
its answer decides the next model, so a pure update can't ask. `Loop` is `Mvu`'s general form: its
step is `(state, msg) => IO[state]`. Most messages still go to the pure `update`; two ask first.
`gui.choice2` shows FLTK's `fl_choice` and gives the button pressed (`None` if the dialog was
closed). The program keeps running behind it, and messages that arrive meanwhile wait their turn.

<!-- snippet: ../../examples/learn/src/main/scala/fptictactoe/step4/TicTacToe.scala#step -->
```scala
/** The update, now in IO: most messages go to the pure `update`, but New
  * game and Close ask first while a game is under way. The dialog waits
  * for an answer; the messages behind it wait too, in order.
  */
def step(gui: Gui, done: Deferred[IO, Unit])(game: Game, msg: Msg): IO[Game] = msg match
  case Msg.NewGame if game.unfinished =>
    gui.choice2("This game isn't finished. Start a new one?", "Keep playing", "New game")
      .map(answer => if answer.contains(1) then Game() else game)
  case Msg.Close =>
    val leave = if game.unfinished then gui.choice2("This game isn't finished. Quit?", "Keep playing", "Quit").map(_.contains(1))
                else IO.pure(true)
    leave.flatMap(yes => done.complete(()).whenA(yes)).as(game)
  case other => IO.pure(update(game, other))

def run(gui: Gui): IO[Unit] =
  ui(gui).use(ui => IO.race(ui.done.get, ui.loop.failed).void)
```

Subscribing to the window's callback replaces FLTK's default one, which hides the window: the close
button becomes a message like the others, and the program ends when `done` is completed. With a
`Loop` the view is called by the step itself:

<!-- snippet: ../../examples/learn/src/main/scala/fptictactoe/step4/TicTacToe.scala#loop -->
```scala
// Subscribing to the window's callback replaces FLTK's default one,
// which hides the window: closing is now a message like the others.
close   <- window.subscribeCallbacks(_ => Msg.Close)
done    <- Resource.eval(Deferred[IO, Unit])
messages = Stream.emits(clicks :+ fresh :+ later.stream :+ close).parJoinUnbounded
show     = (prev: Option[Game], game: Game) =>
             view(gui, squares, status)(prev, game) >> computerTurn(timers, later)(game)
_       <- Resource.eval(show(None, Game()))
loop    <- Loop(Game(), messages) { (game, msg) =>
             step(gui, done)(game, msg).flatTap(next => show(Some(game), next))
           }
```

## The address book

### Step 1: the form

The [address book's form](tutorial-address-book.md#step-3-checking-as-you-type) as model /
update / view. The model is the contact as saved and the contact as the form has it; every keystroke
is a message.

<!-- snippet: ../../examples/learn/src/main/scala/fpaddressbook/step1/Form.scala -->
```scala
package fpaddressbook.step1

/** The model: the contact as saved, and as the form has it now. */
final case class Model(saved: Contact, form: Contact):
  def dirty: Boolean = form != saved

enum Msg:
  case Edited(field: Field, text: String)
  case Favourite(on: Boolean)
  case Category(name: String)
  case Save, Reset, Defaults

def update(m: Model, msg: Msg): Model = msg match
  case Msg.Edited(f, text) => m.copy(form = m.form.set(f, text))
  case Msg.Favourite(on)   => m.copy(form = m.form.copy(favourite = on))
  case Msg.Category(name)  => m.copy(form = m.form.copy(category = name))
  case Msg.Save            => if m.form.problems.isEmpty then m.copy(saved = m.form) else m
  case Msg.Reset           => m.copy(form = m.saved)
  case Msg.Defaults        => m.copy(form = Contact())
```

The layout is the core tutorial's, as core code (`build`), run on the GUI thread by
`window.exec`. `gui.wrap` makes an effect handle for a widget that core code made. It needs the GUI
thread too, so the handles are made in the same call. The inputs are `when = Changed`, so their
callback runs on every keystroke.

<!-- snippet: ../../examples/learn/src/main/scala/fpaddressbook/step1/AddressBook.scala#ui -->
```scala
def ui(gui: Gui): Resource[IO, Ui] =
  for
    window <- gui.window(fltk.Window(420, 390, "Address book"))
    form   <- Resource.eval(window.exec(w => form(gui, build(w))))
    _      <- Resource.eval(window.show)
    // The messages: one stream per widget, merged.
    edits  <- form.inputs.toList.traverse((f, i) => i.subscribeCallbacks(i => Msg.Edited(f, i.value)))
    favs   <- form.favourite.subscribeCallbacks(b => Msg.Favourite(b.isChecked))
    cats   <- form.category.subscribeCallbacks(c => Msg.Category(c.choice.getOrElse("")))
    clicks <- List(form.defaults -> Msg.Defaults, form.reset -> Msg.Reset)
                .traverse((b, m) => b.subscribeCallbacks(_ => m))
    saves  <- form.save.subscribeCallbacks(_ => Msg.Save)
    all     = Stream.emits(edits ++ clicks ++ List(favs, cats, saves)).parJoinUnbounded
    mvu    <- Mvu(Model(example, example), all)(update)(view(gui, window, form))
  yield Ui(window, form, mvu)
```

The view is where the two kinds of widget differ. A label only shows the model. An input also holds
what the user is typing, so writing it back is wrong in two ways:

- **Undo.** Setting an input's text clears its undo history, even when the text is the same
  (`Fl_Input_::static_value`). A view that wrote the email back after each keystroke would leave
  nothing to undo.
- **Keystrokes on their way.** A keystroke changes the input at once, but its message waits its
  turn. If the view of another message (a timer's, a background task's: step 3 has one) wrote the
  model's text into the input, it would put back the old text over what was just typed.

`input.syncValue(prev, next)(select)` avoids both. It writes only when the message changed that text,
and only if the input shows something else. Reset and Defaults change the text, so they're
written. A keystroke's own message gives the text the input already has, so nothing is written.

<!-- snippet: ../../examples/learn/src/main/scala/fpaddressbook/step1/AddressBook.scala#view -->
```scala
/** One gui.exec per message; each part written only if it changed. An
  * input is written only when the message changed its text, and only if
  * the input shows something else: the person typing keeps their cursor
  * and Undo, and keystrokes still on their way aren't overwritten.
  */
def view(gui: Gui, window: Window, form: Form)(prev: Option[Model], m: Model): IO[Unit] =
  val w = form.widgets
  View(gui)(Field.values.toList.map(f => form.inputs(f).syncValue(prev, m)(_.form.get(f))) ++ List(
    View.field(prev, m)(_.form.favourite)(on => w.favourite.setChecked(on)),
    View.field(prev, m)(_.form.category)(c => w.category.value = Contact.categories.indexOf(c)),
    View.field(prev, m)(_.form.problems) { problems =>
      for (f, i) <- w.inputs do
        // "A name or a surname is needed" is about both fields.
        val wrong = problems.contains(f) || (f == Field.Surname && problems.contains(Field.Name))
        i.color = if wrong then Wrong else fltk.Color.Background2
        i.redraw()
      w.status.label = fltk.Labels.escape(problems.values.toList.sorted.mkString("\n"))
    },
    View.field(prev, m)(m => (m.dirty, m.form.problems.isEmpty)) { (dirty, ok) =>
      w.save.active = dirty && ok
      w.reset.active = dirty
    },
    View.field(prev, m)(m => (m.saved.title, m.dirty)) { (title, dirty) =>
      window.core.label = s"$title - Address book${if dirty then " *" else ""}"
    },
  )*)
```

![Step 1](../screenshots/learn_fpaddressbook_step1.png)

### Step 2: the list, the search and the menu

The whole address book of the core tutorial's [step 6](tutorial-address-book.md#step-6-a-menu-bar).
The model has all the contacts, which one is in the form, and the search text. What the list shows
is computed from them:

<!-- snippet: ../../examples/learn/src/main/scala/fpaddressbook/step2/Model.scala#model -->
```scala
/** Everything the window shows, as one value. */
final case class Model(
    contacts: Vector[Contact],
    current: Option[Int], // the contact in the form: its index, or None for a new one
    form: Contact,        // the form as typed
    search: String,
):
  /** The contact as last saved: Reset goes back to it. */
  def saved: Contact = current.fold(Contact())(contacts)
  def dirty: Boolean = form != saved

  /** What the list shows: indices into `contacts`, sorted, matching the search. */
  def shown: Vector[Int] =
    val query = search.trim.toLowerCase
    contacts.indices.filter(i => contacts(i).title.toLowerCase.contains(query))
      .sortBy(i => contacts(i).title.toLowerCase).toVector

  /** The list's selected line (1-based, as FLTK's), 0 for none. */
  def line: Int = current.map(shown.indexOf).filter(_ >= 0).fold(0)(_ + 1)

  def open(i: Option[Int]): Model = copy(current = i, form = i.fold(Contact())(contacts))

  /** Saved, if the form is right; unchanged if not. */
  def save: Model =
    if form.problems.nonEmpty then this
    else current match
      case Some(i) => copy(contacts = contacts.updated(i, form))
      case None    => copy(contacts = contacts :+ form, current = Some(contacts.size))

  def delete: Model = current.fold(this)(i => copy(contacts = contacts.patch(i, Nil, 1)).open(None))
```

The menu's items are values too: `menu.subscribeItems(entries)` adds them and gives the stream of
the messages they carry, whether picked with the mouse or with their shortcut.

<!-- snippet: ../../examples/learn/src/main/scala/fpaddressbook/step2/AddressBook.scala#menu -->
```scala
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
```

Leaving a contact with unsaved changes asks, as in the core tutorial's
[step 5](tutorial-address-book.md#step-5-dont-lose-changes), so this is a `Loop`. A
click in the list is `Msg.Open(line)`. The step finds the contact on that line before asking,
because saving may reorder the list. Find is a message that changes nothing in the model, only
the focus:

<!-- snippet: ../../examples/learn/src/main/scala/fpaddressbook/step2/AddressBook.scala#step -->
```scala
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
```

Two things of the core version are simpler here. The core list callback had to put the selection
back when the user chose Cancel, and it couldn't refill the list from inside its own callback
([FINDINGS §11](../FINDINGS.md#11-bugs-found-in-this-repos-own-code-fixed)). Here the view runs
after the callback has returned, and it syncs the list's selection with the model on every
message. A refused click is put back because the list differs from the model, not because the
model changed:

<!-- snippet: ../../examples/learn/src/main/scala/fpaddressbook/step2/AddressBook.scala#view -->
```scala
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
    View.field(prev, m)(m => (m.current.fold("New contact")(_ => m.saved.title), m.dirty)) { (title, dirty) =>
      window.core.label = s"$title - Address book${if dirty then " *" else ""}"
    },
  )*)
```

### Step 3: saving in the background

The contacts are kept in a file, the [`Store`](tutorial-address-book.md#step-7-keeping-the-contacts-in-a-file)
of the core tutorial. The core program writes it in the save button's callback, on the GUI thread,
and the window waits for the disk. Here a `saver` writes it on a thread for blocking work
(`IO.blocking`). It writes one file at a time: a quick run of changes is written once, as the
latest. `Preferences` serialises its own calls, so it can be used from any thread.

<!-- snippet: ../../examples/learn/src/main/scala/fpaddressbook/step3/AddressBook.scala#saver -->
```scala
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
```

The step hands every model's contacts to the saver; the saver doesn't write the ones already on
disk. After each write it sends `Msg.Stored`, and the model keeps what's on disk, so the title can
say "(saving)" until then. The file is read before the window opens, also off the GUI thread.

<!-- snippet: ../../examples/learn/src/main/scala/fpaddressbook/step3/AddressBook.scala#ui -->
```scala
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
```

![Step 3](../screenshots/learn_fpaddressbook_step3.png)

Closing the window releases the resources in reverse order: the loop stops, then the saver, whose
release writes what's still unwritten, and waits for a write under way. The saver's messages are a
reason for the inputs' `syncValue(prev, next)`: a `Stored` message arriving between a keystroke
and its message doesn't put the old text back. The step 3 check calls the view with such a message
and checks it.

## What to read next

- [Rules of the fp layer](concepts-fp-rules.md): `gui.exec`, resources, modal dialogs.
- [fp and core side by side](../FP-VS-CORE.md): the same programs in both styles.
- [Functional UI architectures](../research/fp-architectures.md): what else could be built on this.
