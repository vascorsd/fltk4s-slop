// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** A table with column headers, drawn cell by cell from a Scala collection.
  * Clicking a header sorts the rows by that column; clicking it again
  * reverses the order. Clicking a row selects it.
  */
object PlanetTable:
  final case class Planet(name: String, diameterKm: Int, distanceMkm: Int, dayHours: Int):
    def cells: Vector[String] = Vector(name, diameterKm.toString, distanceMkm.toString, dayHours.toString)

  val headers = Vector("Planet", "Diameter (km)", "Distance (Mkm)", "Day (hours)")
  val planets = Vector( // NASA's planetary fact sheet, rounded
    Planet("Mercury", 4879, 58, 4223), Planet("Venus", 12104, 108, 2802),
    Planet("Earth", 12756, 150, 24), Planet("Mars", 6792, 228, 25),
    Planet("Jupiter", 142984, 779, 10), Planet("Saturn", 120536, 1432, 11),
    Planet("Uranus", 51118, 2867, 17), Planet("Neptune", 49528, 4515, 16),
  )
  def ordering(col: Int): Ordering[Planet] =
    if col == 0 then Ordering.by((p: Planet) => p.name) else Ordering.by((p: Planet) => p.cells(col).toInt)

  def main(args: Array[String]): Unit =
    val window = Window(480, 250, "Planets")
    val table  = TableRow(10, 10, 460, 230)
    table.rows = planets.size
    table.cols = headers.size
    table.colHeader = true
    table.colHeaderHeight = 26
    table.setRowHeightAll(24)
    table.setColWidthAll(112)
    table.end() // a table is a group: without end() the next widgets would go inside it
    window.end()

    var shown      = planets // in the order shown
    var sortedBy   = -1
    var descending = false

    table.drawCell { (t, ctx, row, col, x, y, w, h) =>
      ctx match
        case TableContext.ColHeader =>
          val arrow = if col != sortedBy then "" else if descending then " ▼" else " ▲"
          Draw.drawBox(BoxType.ThinUpBox, x, y, w, h, t.colHeaderColor)
          Draw.setDrawColor(Color.Black)
          Draw.setFont(Font.HelveticaBold, 13)
          Draw.drawTextBox(headers(col) + arrow, x, y, w, h, Align.Center)
        case TableContext.Cell =>
          Draw.clipped(x, y, w, h) { // the text must not spill into the next cell
            Draw.setDrawColor(if t.rowSelected(row) then Color.fromHex(0xcfe0fa) else Color.White)
            Draw.rectf(x, y, w, h)
            Draw.setDrawColor(Color.Black)
            Draw.setFont(Font.Helvetica, 13)
            Draw.drawTextBox(shown(row).cells(col), x + 6, y, w - 12, h, if col == 0 then Align.Left else Align.Right)
            Draw.setDrawColor(Color.Light2)
            Draw.rect(x, y, w, h) // grid lines
          }
        case _ => ()
    }

    // The callback runs for pushes and releases on cells and headers alike:
    // callbackContext says where, App.event what.
    table.setCallback { t =>
      if t.callbackContext == TableContext.ColHeader && App.event == Event.Push then
        val col = t.callbackCol
        descending = col == sortedBy && !descending // the same header again: reverse
        sortedBy = col
        shown = planets.sorted(using if descending then ordering(col).reverse else ordering(col))
        t.selectAllRows(TableRowSelectFlag.Deselect) // selections are row numbers, not planets
        t.redraw()
    }

    window.show()
    App.run()
