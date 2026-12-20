package fltkhs

import fltk.*
import harness.Find

/** Checks [[TreeOfTables]] from outside: each tree item holds a table, the
  * tables draw their math (C's `%g` for exponents, N/A for division by
  * zero), and a table keeps its height and at most 718 px of width.
  */
object TreeOfTablesCheck extends harness.Example:
  def source = harness.Source.fltkhs("c-examples/tree-of-tables.c", harness.Source.fltk("examples/tree-of-tables.cxx"))
  def run(): Unit = _root_.fltkhs.TreeOfTables.main(Array.empty)

  /** The texts `t` draws in its cells in view, by (row, col): `Fl_Table::draw`
    * (src/Fl_Table.cxx) draws them last, row by row. `visibleCells` holds
    * what FLTK's `visible_cells(r1, r2, c1, c2)` sets (FL/Fl_Table.H): the
    * top and bottom rows, then the left and right columns.
    */
  private def cellTexts(t: Table): Map[(Int, Int), String] =
    val (r1, r2, c1, c2) = t.visibleCells
    val cells = for r <- r1 to r2; c <- c1 to c2 yield (r, c)
    cells.zip(Find.drawnTexts(t).takeRight(cells.size)).toMap

  /** The text drawn in cell (row, col) of `t`, scrolled so it's in view. */
  private def cell(t: Table, row: Int, col: Int): String =
    t.rowPosition = row
    t.colPosition = col
    try cellTexts(t).getOrElse((row, col), throw AssertionError(s"cell $row, $col not in view: ${t.visibleCells}"))
    finally { t.rowPosition = 0; t.colPosition = 0 }

  override def selfTest(): Unit =
    val tree  = Find.all[Tree].head
    val paths = Seq("Arithmetic/Addition", "Arithmetic/Subtract", "Arithmetic/Multiply", "Arithmetic/Divide", "Misc/Exponent", "Misc/Sin*Cos")
    val tables = paths.map { p =>
      val item = tree.findItem(p).getOrElse(throw AssertionError(s"no item '$p'"))
      p -> item.widget.collect { case t: Table => t }.getOrElse(throw AssertionError(s"item '$p' holds ${item.widget}"))
    }.toMap
    // Tree is not a GroupExt in our hierarchy (cfltk exposes Fl_Tree as a widget), so `parent` is None; compare pointers.
    assert(tables.values.forall(_.parentWidget.contains(tree)), "tables are the tree's children")
    assert(tree.root.get.label == "Math Tables" && tree.selectMode == TreeSelect.None)

    val addition = cellTexts(tables("Arithmetic/Addition"))
    assert(addition.get((2, 3)).contains("5") && addition.forall { case ((r, c), s) => s == s"${r + c}" }, addition.toString)
    val exponent = tables("Misc/Exponent")
    assert(cell(exponent, 2, 10) == "1024" && cell(exponent, 10, 10) == "1e+10" && cell(exponent, 8, 7) == "2.09715e+06")
    assert(cell(tables("Arithmetic/Divide"), 1, 0) == "N/A")

    val t = tables("Arithmetic/Divide")
    t.resize(t.x, t.y, 900, t.h + 50)
    assert(t.w == 718 && t.h == 156, s"size ${t.w}x${t.h} (max width 718, height 156)")
