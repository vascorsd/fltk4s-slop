// The address book in the fp layer, step 3 of the scala-native-fltk tutorial (docs/manual/tutorial-mvu.md). CC0-1.0: copy freely.

package fpaddressbook.step3

import java.time.LocalDate

import scala.util.Try

/** The text fields of a contact, so a message can say which one changed. */
enum Field:
  case Name, Surname, Email, Phone, Birthday

/** One person in the address book, as in the core tutorial. */
final case class Contact(
    name: String = "",
    surname: String = "",
    email: String = "",
    phone: String = "",
    birthday: String = "",
    favourite: Boolean = false,
    category: String = "Friends",
):
  def title: String = Seq(surname, name).map(_.trim).filter(_.nonEmpty).mkString(", ") match
    case "" => "(no name)"
    case t  => t

  def get(f: Field): String = f match
    case Field.Name     => name
    case Field.Surname  => surname
    case Field.Email    => email
    case Field.Phone    => phone
    case Field.Birthday => birthday

  def set(f: Field, text: String): Contact = f match
    case Field.Name     => copy(name = text)
    case Field.Surname  => copy(surname = text)
    case Field.Email    => copy(email = text)
    case Field.Phone    => copy(phone = text)
    case Field.Birthday => copy(birthday = text)

  /** What's wrong, by field; empty when the contact can be saved. */
  def problems: Map[Field, String] =
    List(
      Option.when(name.trim.isEmpty && surname.trim.isEmpty)(Field.Name -> "A name or a surname is needed."),
      Option.when(email.nonEmpty && !email.matches("""[^@\s]+@[^@\s]+\.[^@\s]+"""))(
        Field.Email -> "An e-mail looks like jane@example.org."),
      Option.when(phone.nonEmpty && !phone.matches("""\+?[0-9 ()-]{3,}"""))(
        Field.Phone -> "A phone number has digits, spaces and + ( ) - only."),
      Option.when(birthday.nonEmpty && !Contact.isPastDate(birthday))(
        Field.Birthday -> "A birthday is a date like 1990-12-31, not in the future."),
    ).flatten.toMap

object Contact:
  val categories = List("Family", "Friends", "Work", "Other")

  /** A real date (no 30 February), today or before. */
  def isPastDate(s: String): Boolean = Try(LocalDate.parse(s)).toOption.exists(!_.isAfter(LocalDate.now()))
