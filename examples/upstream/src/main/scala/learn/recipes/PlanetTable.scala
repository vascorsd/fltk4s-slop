package learn.recipes

import fltk.*
import harness.Find
import _root_.recipes.PlanetTable.{headers, planets}

/** A table with column headers, drawn cell by cell; a click on a header
  * sorts by that column, a second click reverses. The header clicks are
  * real mouse events through FLTK's dispatch, and the order is read back
  * from what the table draws.
  */
object PlanetTable extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/PlanetTable.scala",
    "I want a table with column headers that sorts when a header is clicked",
    harness.Ref("FLTK examples/table-sort.cxx",
      "https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/table-sort.cxx"),
    harness.Ref("NASA Planetary Fact Sheet", "https://nssdc.gsfc.nasa.gov/planetary/factsheet/"),
  )
  def run(): Unit = _root_.recipes.PlanetTable.main(Array.empty)

  override def selfTest(): Unit =
    val table = Find.all[TableRow].head
    val names = planets.map(_.name).toList
    def texts = Find.drawnTexts(table)
    def order = texts.filter(names.contains)
    def click(ctx: TableContext, row: Int, col: Int): Unit =
      val (x, y, w, h) = table.findCell(ctx, row, col).getOrElse(throw AssertionError(s"no cell $row, $col"))
      Find.click(table, x + w / 2, y + h / 2)

    assert(order == names, s"before sorting: $order")
    assert(headers.forall(texts.contains), s"headers: ${texts.take(4)}")

    click(TableContext.ColHeader, 0, 1) // Diameter: as numbers, not as text
    val bySize = List("Mercury", "Mars", "Venus", "Earth", "Neptune", "Uranus", "Saturn", "Jupiter")
    assert(order == bySize, s"by diameter: $order")
    assert(texts.contains("Diameter (km) ▲"), s"no arrow: ${texts.take(4)}")

    click(TableContext.ColHeader, 0, 1) // again: largest first
    assert(order == bySize.reverse, s"by diameter, largest first: $order")
    assert(texts.contains("Diameter (km) ▼"), s"no down arrow: ${texts.take(4)}")

    click(TableContext.ColHeader, 0, 0) // another column: ascending again, the arrow moves
    assert(order == names.sorted, s"by name: $order")
    assert(texts.contains("Planet ▲") && texts.contains("Diameter (km)"), s"arrows: ${texts.take(4)}")

    // For the screenshot: largest first, the first row (Jupiter) selected by a click.
    click(TableContext.ColHeader, 0, 1)
    click(TableContext.ColHeader, 0, 1)
    assert(order.headOption.contains("Jupiter"), s"$order")
    click(TableContext.Cell, 0, 0)
    assert(table.rowSelected(0) && !table.rowSelected(1), "a click on row 0 didn't select it alone")
    // Sorting clears the selection: selected rows are numbers, they don't follow the planets.
    click(TableContext.ColHeader, 0, 1)
    assert(!table.rowSelected(0), "the selection survived a sort")
    click(TableContext.ColHeader, 0, 1)
    click(TableContext.Cell, 0, 0)
