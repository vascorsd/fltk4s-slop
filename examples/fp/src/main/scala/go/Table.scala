// Ported from go-fltk `examples/table/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/table/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/upstream/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/go/Table.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package go

import cats.effect.{IO, Resource}
import scala.collection.mutable

import fltk.effect.*

/** go-fltk examples/table/main.go: a TableRow with row and column headers,
  * everything drawn in the drawCell hook (core code: drawing is synchronous).
  * The hook records the cells it drew (GUI-thread state, read by the test
  * with `exec`).
  */
object Table extends harness.FpExample:
  def name    = "go/table"
  def mirrors = Some("examples/upstream/src/main/scala/go/Table.scala")

  import fltk.{Draw, TableContext}

  final case class Ui(win: Window, table: Widget[fltk.TableRow], drawn: mutable.Set[(Int, Int)])

  def ui(gui: Gui): Resource[IO, Ui] =
    val drawn = mutable.Set.empty[(Int, Int)]
    for
      win   <- gui.window(300, 200, "")
      table <- win.child {
                 val table = fltk.TableRow(5, 5, 295, 190)
                 table.colHeader = true
                 table.rowHeader = true
                 table.cols = 3
                 table.rows = 4
                 table.drawCell { (_, tc, row, col, x, y, w, h) =>
                   if tc == TableContext.Cell then
                     drawn += ((row, col))
                     Draw.setFont(Font.Helvetica, 14)
                     Draw.drawBox(BoxType.FlatBox, x, y, w, h, Color.Black)
                     Draw.drawBox(BoxType.FlatBox, x + 1, y + 1, w - 2, h - 2, Color.White)
                     Draw.setDrawColor(Color.Black)
                     Draw.drawTextBox(s"${row + col}", x, y, w, h, Align.Center)
                   if tc == TableContext.RowHeader then
                     Draw.setFont(Font.HelveticaBold, 14)
                     Draw.drawBox(BoxType.UpBox, x, y, w, h, Color.Background)
                     Draw.setDrawColor(Color.Black)
                     Draw.drawTextBox(s"row ${row + 1}", x, y, w, h, Align.Center)
                   if tc == TableContext.ColHeader then
                     Draw.setFont(Font.HelveticaBold, 14)
                     Draw.drawBox(BoxType.UpBox, x, y, w, h, Color.Background)
                     Draw.setDrawColor(Color.Black)
                     Draw.drawTextBox(s"col ${col + 1}", x, y, w, h, Align.Center)
                 }
                 table.end()
                 table
               }
      _     <- Resource.eval(win.show)
    yield Ui(win, table, drawn)

  def awaitDone(ui: Ui): IO[Unit] = ui.win.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    import fltk.{TableRowSelectFlag, TableRowSelectMode}
    for
      // a redraw draws all 12 cells (they fit in the table)
      _ <- table.exec { t => drawn.clear(); t.redraw(); fltk.App.flush() }
      d <- gui.exec(drawn.toSet)
      all = (for r <- 0 until 4; c <- 0 until 3 yield (r, c)).toSet
      _ <- harness.Check(d == all, s"drawn $d")
      // TableRow: whole-row selection
      _ <- table.exec { table =>
             table.selectMode = TableRowSelectMode.Multi
             assert(table.selectRow(1) && table.selectRow(3) && !table.selectRow(9))
             assert(table.rowSelected(1) && !table.rowSelected(2) && table.rowSelected(3))
             table.selectRow(1, TableRowSelectFlag.Toggle)
             assert(!table.rowSelected(1))
             table.selectAllRows(TableRowSelectFlag.Deselect)
             assert((0 until 4).forall(!table.rowSelected(_)))
           }
    yield ()
