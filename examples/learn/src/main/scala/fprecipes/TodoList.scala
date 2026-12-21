// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package fprecipes

import cats.effect.{IO, Resource}
import fs2.Stream
import fs2.concurrent.SignallingRef

import fltk.effect.*

/** A to-do list with a check box per item, in the fp layer: the model is a
  * list of to-dos, and `keyedChildren` keeps one row per to-do, by id. A row
  * that stays keeps its widget (and so its tick and focus); a removed one is
  * deleted; a new one is made.
  */
object TodoList extends FltkApp.Simple:
  final case class Todo(id: Int, text: String, done: Boolean = false)
  final case class Model(todos: Vector[Todo], nextId: Int)

  enum Msg:
    case Add(text: String)
    case Toggle(id: Int, done: Boolean)
    case RemoveDone

  val start = Model(Vector(Todo(1, "Buy bread"), Todo(2, "Water the plants"), Todo(3, "Call Ana")), 4)

  def update(m: Model, msg: Msg): Model = msg match
    case Msg.Add(text) if text.trim.isEmpty => m
    case Msg.Add(text)       => Model(m.todos :+ Todo(m.nextId, text.trim), m.nextId + 1)
    case Msg.Toggle(id, d)   => m.copy(todos = m.todos.map(t => if t.id == id then t.copy(done = d) else t))
    case Msg.RemoveDone      => m.copy(todos = m.todos.filterNot(_.done))

  /** A row: a check box whose clicks become Toggle messages. */
  def row(rows: Widget[fltk.Pack], toggles: Emitter[Msg])(id: Int, text: String): Resource[IO, Widget[fltk.CheckButton]] =
    for
      box    <- rows.child { val b = fltk.CheckButton(0, 0, 280, 24); b.label = fltk.Labels.escape(text); b }
      clicks <- box.subscribeCallbacks(b => Msg.Toggle(id, b.value))
      _      <- clicks.foreach(toggles.send).compile.drain.background
    yield box

  final case class Ui(window: Window, entry: Widget[fltk.Input], add: Widget[fltk.ReturnButton],
      rows: Widget[fltk.Pack], status: Frame, removeDone: Button, shown: KeyedChildren[(Int, String)], mvu: Mvu[Model])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      window     <- gui.window(320, 300, "To do")
      entry      <- window.child(fltk.Input(10, 10, 220, 28))
      add        <- window.child(fltk.ReturnButton(240, 10, 70, 28, "Add"))
      // The rows: a Pack stacks them (and grows to fit them) in a Scroll,
      // which shows a scrollbar when they don't fit. The frame is the
      // Scroll's: a Pack draws its own box over its children.
      area       <- window.child { val s = fltk.Scroll(10, 48, 300, 170); s.box = fltk.BoxType.DownBox; s }
      rows       <- area.child(fltk.Pack(12, 50, 280, 166))
      status     <- window.frame(10, 224, 300, 24)
      removeDone <- window.button(10, 258, 140, 30, "Remove done")
      _          <- Resource.eval(status.setAlign(fltk.Align.Left | fltk.Align.Inside) >> window.show)
      // The rows follow a list of keys: a to-do's id, and its text (which
      // never changes). Its tick isn't in the key: the check box has it.
      keys       <- Resource.eval(SignallingRef[IO].of(List.empty[(Int, String)]))
      toggles    <- Emitter[Msg]
      shown      <- rows.keyedChildren(keys)((id, text) => row(rows, toggles)(id, text))
      adds       <- add.subscribeCallbacks(_ => Msg.Add(entry.core.value)) // read in the callback
      removes    <- removeDone.subscribeCallbacks(_ => Msg.RemoveDone)
      view        = (prev: Option[Model], m: Model) =>
                      keys.set(m.todos.map(t => (t.id, t.text)).toList) >>
                        View(gui)(
                          View.field(prev, m)(_.nextId)(_ => entry.core.value = ""), // added: clear the field
                          View.field(prev, m)(_.todos) { todos =>
                            status.core.label = s"${todos.count(_.done)} of ${todos.size} done"
                            removeDone.core.active = todos.exists(_.done)
                          },
                        )
      mvu        <- Mvu(start, Stream(adds, removes, toggles.stream).parJoinUnbounded)(update)(view)
    yield Ui(window, entry, add, rows, status, removeDone, shown, mvu)

  def run(gui: Gui): IO[Unit] =
    ui(gui).use(ui => IO.race(ui.window.closeRequested, IO.race(ui.mvu.failed, ui.shown.failed)).void)
