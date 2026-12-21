// Address book, step 2 of the scala-native-fltk tutorial (docs/manual/tutorial-address-book.md). CC0-1.0: copy freely.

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
