// The address book in the fp layer, step 1 of the scala-native-fltk tutorial (docs/manual/tutorial-mvu.md). CC0-1.0: copy freely.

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
