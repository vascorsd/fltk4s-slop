// The address book in the fp layer, step 1 of the scala-native-fltk tutorial (docs/manual/tutorial-mvu.md). CC0-1.0: copy freely.

package fpaddressbook.step1

import cats.effect.{IO, Resource}
import cats.syntax.all.*
import fs2.Stream

import fltk.effect.*

/** Step 1: the address book's form, model / update / view. Every keystroke
  * is a message; the view writes the model back without breaking Undo.
  */
object AddressBook extends FltkApp.Simple:
  /** The form's widgets, made by core code on the GUI thread. */
  final case class Widgets(inputs: Map[Field, fltk.Input], favourite: fltk.CheckButton, category: fltk.Choice,
      status: fltk.Frame, defaults: fltk.Button, reset: fltk.Button, save: fltk.ReturnButton)

  final case class Ui(window: Window, form: Form, mvu: Mvu[Model])

  /** Effect handles for the widgets `build` made; the window deletes them. */
  final case class Form(widgets: Widgets, inputs: Map[Field, Input], favourite: Widget[fltk.CheckButton],
      category: Widget[fltk.Choice], defaults: Button, reset: Button, save: Widget[fltk.ReturnButton])

  def form(gui: Gui, w: Widgets): Form = // GUI thread: wrap needs it
    Form(w, w.inputs.map((f, i) => f -> gui.wrap(i)), gui.wrap(w.favourite), gui.wrap(w.category),
      gui.wrap(w.defaults), gui.wrap(w.reset), gui.wrap(w.save))

  // ANCHOR: layout
  /** The layout of the core tutorial's step 3, as core code. */
  def build(window: fltk.Window): Widgets =
    window.begin()
    val grid = fltk.Grid(0, 0, window.w, window.h)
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
    for i <- inputs.values do i.when = fltk.CallbackTrigger.Changed // every keystroke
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
    window.end()
    window.resizable(grid)
    Widgets(inputs, favourite, category, status, defaults, reset, save)
  // ANCHOR_END: layout

  val example = Contact("Jane", "Doe", "jane@example.org", "+1 555 0100", "1990-04-01", favourite = true)
  val Wrong   = fltk.Color.rgb(255, 215, 215)

  // ANCHOR: ui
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
  // ANCHOR_END: ui

  // ANCHOR: view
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
  // ANCHOR_END: view

  def run(gui: Gui): IO[Unit] =
    ui(gui).use(ui => IO.race(ui.window.closeRequested, ui.mvu.failed).void)
