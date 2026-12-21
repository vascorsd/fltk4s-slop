// Address book, step 7 of the scala-native-fltk tutorial (docs/manual/tutorial-address-book.md). CC0-1.0: copy freely.

package addressbook.step7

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
