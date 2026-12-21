// The address book in the fp layer, step 3 of the scala-native-fltk tutorial (docs/manual/tutorial-mvu.md). CC0-1.0: copy freely.

package fpaddressbook.step3

// ANCHOR: model
/** Everything the window shows, as one value. */
final case class Model(
    contacts: Vector[Contact],
    current: Option[Int], // the contact in the form: its index, or None for a new one
    form: Contact,        // the form as typed
    search: String,
    stored: Vector[Contact], // the contacts as last written to disk
):
  /** The contact as last saved: Reset goes back to it. */
  def saved: Contact = current.fold(Contact())(contacts)
  def dirty: Boolean = form != saved
  /** Whether the contacts on disk are behind the ones here. */
  def unstored: Boolean = contacts != stored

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
// ANCHOR_END: model

object Model:
  val examples = Vector(
    Contact("Jane", "Doe", "jane@example.org", "+1 555 0100", "1990-04-01", favourite = true),
    Contact("John", "Smith", "john@example.org", category = "Work"),
    Contact("Ana", "Silva", phone = "+351 210 000 000", category = "Family"),
  )
  /** The contacts loaded, or the examples if there were none on disk. */
  def apply(onDisk: Option[Vector[Contact]]): Model =
    val contacts = onDisk.getOrElse(examples)
    Model(contacts, None, Contact(), "", onDisk.getOrElse(Vector.empty)).open(contacts.indices.headOption)

enum Msg:
  case Edited(field: Field, text: String)
  case Favourite(on: Boolean)
  case Category(name: String)
  case Search(text: String)
  case Open(line: Int) // a click in the list: a 1-based line, 0 for none
  case Stored(contacts: Vector[Contact]) // from the saver: these are on disk now
  case New, Save, Delete, Reset, Defaults, Find, Close

/** The pure part of the update: every message but those that may ask. */
def update(m: Model, msg: Msg): Model = msg match
  case Msg.Edited(f, text) => m.copy(form = m.form.set(f, text))
  case Msg.Favourite(on)   => m.copy(form = m.form.copy(favourite = on))
  case Msg.Category(name)  => m.copy(form = m.form.copy(category = name))
  case Msg.Search(text)    => m.copy(search = text)
  case Msg.Stored(cs)      => m.copy(stored = cs)
  case Msg.Open(line)      => if line > 0 then m.open(Some(m.shown(line - 1))) else m
  case Msg.New             => m.open(None)
  case Msg.Save            => m.save
  case Msg.Delete          => m.delete
  case Msg.Reset           => m.copy(form = m.saved)
  case Msg.Defaults        => m.copy(form = Contact())
  case Msg.Find | Msg.Close => m // effects only: see `step`
