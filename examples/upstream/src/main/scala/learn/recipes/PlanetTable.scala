package learn.recipes

import scala.util.Using

import fltk.*
import harness.Find
import _root_.recipes.PlanetTable.{headers, ordering, planets}

/** A table with column headers, drawn cell by cell. The check reads what
  * the table draws: the planets in order, the headers, and a selected row in
  * its own colour; and the orderings the headers sort by. Sorting on a header
  * click isn't checked: the program sorts when the table's callback reports a
  * push on a header, which only a real click sets (cfltk can't set event data).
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

    assert(order == names, s"before sorting: $order")
    assert(headers.forall(texts.contains), s"headers: ${texts.take(4)}")
    assert(!texts.exists(t => t.endsWith(" ▲") || t.endsWith(" ▼")), s"an arrow before sorting: ${texts.take(4)}")

    // The orderings a header click sorts by. Diameter: as numbers, not as text.
    def sortedBy(col: Int) = planets.sorted(using ordering(col)).map(_.name).toList
    val bySize = List("Mercury", "Mars", "Venus", "Earth", "Neptune", "Uranus", "Saturn", "Jupiter")
    assert(sortedBy(1) == bySize, s"by diameter: ${sortedBy(1)}")
    assert(sortedBy(0) == names.sorted, s"by name: ${sortedBy(0)}")
    // Not checked: a click on a header sorting the rows (again: reversing them),
    // its arrow, and a sort clearing the selection, as cfltk can't set event
    // data (the mouse position).

    // A selected row is drawn in its own colour, the others white.
    assert(table.selectRow(0) && table.rowSelected(0) && !table.rowSelected(1), "row 0 not selected alone")
    def background(row: Int) =
      val (x, y, _, _) = table.findCell(TableContext.Cell, row, 0).getOrElse(throw AssertionError(s"no cell $row, 0"))
      Using.resource(ImageSurface(table.w, table.h)) { surf =>
        surf.draw(table)
        Using.resource(surf.image()) { img =>
          val px = img.toRgbData
          val i  = ((y - table.y + 3) * img.dataW + (x - table.x + 3)) * img.depth
          (px(i) & 0xff, px(i + 1) & 0xff, px(i + 2) & 0xff)
        }
      }
    val (r, g, b) = background(0) // 0xcfe0fa, give or take the colour space
    assert(b - r > 30 && r < 0xe8, s"selected row 0: ${(r, g, b)}")
    val (r1, g1, b1) = background(1)
    assert(List(r1, g1, b1).forall(_ > 0xf0), s"row 1: ${(r1, g1, b1)}")
