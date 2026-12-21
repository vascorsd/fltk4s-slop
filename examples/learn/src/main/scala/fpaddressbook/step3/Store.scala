// The address book in the fp layer, step 3 of the scala-native-fltk tutorial (docs/manual/tutorial-mvu.md). CC0-1.0: copy freely.

package fpaddressbook.step3

import fltk.Preferences

/** The contacts on disk, in an FLTK preferences file: `dir/contacts.prefs`,
  * a text file with one group per contact. Each call opens the file and
  * closes it again, and closing is what writes it.
  */
final class Store(dir: String):
  val file = java.io.File(dir, "contacts.prefs")

  private def open() = Preferences.fromPath(dir, "scala-native-fltk", "contacts")

  def load(): Vector[Contact] =
    val prefs = open()
    try
      (0 until prefs.groupCount).toVector.map { i =>
        val g = prefs.group(i)
        Contact(g.getString("name", ""), g.getString("surname", ""), g.getString("email", ""),
          g.getString("phone", ""), g.getString("birthday", ""), g.getInt("favourite", 0) == 1,
          g.getString("category", "Friends"))
      }
    finally prefs.close()

  def save(contacts: Vector[Contact]): Unit =
    val prefs = open()
    try
      prefs.deleteAllGroups()
      for (c, i) <- contacts.zipWithIndex do
        val g = prefs.group(f"contact$i%04d") // groups keep the order they're made in
        g.setString("name", c.name)
        g.setString("surname", c.surname)
        g.setString("email", c.email)
        g.setString("phone", c.phone)
        g.setString("birthday", c.birthday)
        g.setInt("favourite", if c.favourite then 1 else 0)
        g.setString("category", c.category)
    finally prefs.close()
