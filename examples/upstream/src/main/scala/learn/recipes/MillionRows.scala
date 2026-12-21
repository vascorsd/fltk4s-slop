package learn.recipes

import scala.util.Using

import fltk.*
import harness.Find

/** A million rows: a draw asks only for the cells on screen, a few dozen,
  * wherever the table is scrolled to; "Go to the end" shows the last row.
  */
object MillionRows extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/MillionRows.scala",
    "I want a table of a million rows that doesn't slow down",
  )
  def run(): Unit = _root_.recipes.MillionRows.main(Array.empty)

  import _root_.recipes.MillionRows as P

  /** Cells drawn by one offscreen draw of `t`. */
  private def cellsDrawn(t: Table): Long =
    val before = P.drawn
    Using.resource(ImageSurface(t.w, t.h))(_.draw(t))
    P.drawn - before

  override def selfTest(): Unit =
    val t = Find.all[Table].head
    assert(t.rows == 1_000_000 && t.rowHeight(999_999) == 22, s"${t.rows} rows, the last ${t.rowHeight(999_999)} high")
    assert(P.cell(15, 1) == "256" && P.cell(999_999, 0) == "1000000" && P.cell(254, 2) == "0xff", "cell values")
    val top = cellsDrawn(t)
    assert(top > 0 && top <= 60, s"$top cells drawn at the top")
    Find.labelled[Button]("Go to the end").doCallback()
    assert(t.topRow >= 1_000_000 - 15, s"top row ${t.topRow} after Go to the end")
    val end = cellsDrawn(t)
    assert(end > 0 && end <= 60, s"$end cells drawn at the end")
    t.rowPosition = 0 // back to the top, for the screenshot
