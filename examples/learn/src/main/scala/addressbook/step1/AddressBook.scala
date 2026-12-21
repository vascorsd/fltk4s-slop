// Address book, step 1 of the scala-native-fltk tutorial (docs/manual/tutorial-address-book.md). CC0-1.0: copy freely.

package addressbook.step1

import fltk.*

/** Step 1: the form alone, laid out by a Grid. */
object AddressBook:
  val categories = List("Family", "Friends", "Work", "Other")

  def main(args: Array[String]): Unit =
    val window = Window(420, 290, "Address book")
    val grid   = Grid(0, 0, 420, 290)
    grid.setLayout(rows = 8, cols = 2, margin = 10, gap = 6)

    // One row of the form: a caption on the left, the field on the right.
    def row[W <: Widget](r: Int, caption: String, field: W): W =
      val label = Frame()
      label.label = caption
      label.align = Align.Right | Align.Inside
      grid.setWidget(label, r, 0)
      grid.setWidget(field, r, 1)
      grid.setRowHeight(r, 28)
      grid.setRowWeight(r, 0) // a fixed height: extra space goes to the last row
      field

    val name      = row(0, "Name", Input())
    val surname   = row(1, "Surname", Input())
    val email     = row(2, "E-mail", Input())
    val phone     = row(3, "Phone", Input())
    val birthday  = row(4, "Birthday", Input())
    val favourite = row(5, "", CheckButton())
    val category  = row(6, "Category", Choice())
    favourite.label = "Favourite"
    birthday.tooltip = "Year-month-day, like 1990-12-31"
    category.addChoice(categories.mkString("|"))
    category.value = 1

    // The captions keep their width; the fields take the rest.
    grid.setColWidth(0, 80)
    grid.setColWeight(0, 0)
    grid.setColWeight(1, 1)
    grid.end()

    window.resizable(grid)
    window.sizeRange(300, 290)
    window.end()
    window.show()
    App.run()
