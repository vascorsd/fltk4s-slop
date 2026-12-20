// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** A list with columns to pick from: a click shows the line's details under
  * the list, a double-click opens the contact in a window of its own.
  */
object ContactList:
  final case class Contact(name: String, phone: String, city: String)

  val contacts = Vector(
    Contact("Ada Lovelace", "555-0101", "London"),
    Contact("Alan Turing", "555-0102", "Manchester"),
    Contact("Grace Hopper", "555-0103", "New York"),
    Contact("Edsger Dijkstra", "555-0104", "Austin"),
    Contact("Barbara Liskov", "555-0105", "Boston"),
  )

  def main(args: Array[String]): Unit =
    val window = Window(400, 240, "Contacts")
    val list   = HoldBrowser(10, 10, 380, 160)
    list.columnWidths = Seq(150, 110) // tab-separated columns; the last one takes the rest
    for c <- contacts do list.add(s"${c.name}\t${c.phone}\t${c.city}")
    val details = Frame(10, 180, 380, 50, "Click a contact, double-click to open it.")
    details.align = Align.Left | Align.Inside
    window.end()

    // The window a double-click opens: made once, filled in and shown again each time.
    val card     = Window(260, 110, "Contact")
    val cardText = Frame(10, 10, 240, 90)
    cardText.labelSize = 16
    card.end()

    list.setCallback { l =>
      contacts.lift(l.value - 1).foreach { c => // lines start at 1; 0 is "nothing selected"
        details.label = s"${c.name}, ${c.city}. Phone ${c.phone}."
        // The second click of a double-click. Check the event too: the click
        // count stays set after the mouse is released, while arrow keys move the selection.
        if App.event == Event.Released && App.eventClicks > 0 then
          card.label = c.name
          cardText.label = s"${c.name}\n${c.phone}\n${c.city}"
          card.show()
      }
    }

    window.show()
    App.run()
