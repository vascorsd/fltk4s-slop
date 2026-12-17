// Ported from fltk-rs `fltk/examples/widget_table.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/widget_table.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/WidgetTable.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}

import fltk.TableContext
import fltk.effect.*
import harness.Check

/** fltk-rs examples/widget_table.rs: TableExt.findCell places buttons on the
  * cells, using the table as a group. A static layout: built by core code,
  * the program is a resource.
  */
object WidgetTable extends harness.FpExample:
  def name    = "rs/widget_table"
  def mirrors = Some("examples/upstream/src/main/scala/rs/WidgetTable.scala")

  final case class Ui(win: Window, table: Widget[fltk.Table])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      built <- PortKit.built(gui) {
                 val win   = fltk.Window().withSize(500, 400)
                 val table = fltk.Table().withSize(400, 130).centerOfParent()
                 table.box = BoxType.NoBox
                 table.scrollbarSize = -1
                 table.rows = 5
                 table.cols = 5
                 for i <- 0 until 5; j <- 0 until 5 do
                   table.findCell(TableContext.Cell, i, j).foreach { (x, y, w, h) =>
                     fltk.Button(x, y, w, h).withLabel((i + j).toString)
                   }
                 table.end()
                 win.end()
                 (win, gui.wrap(table))
               }
      (win, table) = built
      _     <- Resource.eval(win.show)
    yield Ui(win, table)

  def awaitDone(ui: Ui): IO[Unit] = ui.win.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    for
      r <- ui.table.exec { t =>
             val b = t.child(1 * 5 + 2).get
             (t.childCount, b.label, (b.x, b.y, b.w, b.h), t.findCell(TableContext.Cell, 1, 2), t.scroll.isDefined)
           }
      (n, label, at, cell, scroll) = r
      _ <- Check(n == 25, s"$n children")
      _ <- Check(label == "3", s"label '$label'")
      _ <- Check(cell.contains(at), s"button at $at, cell at $cell")
      _ <- Check(scroll, "no internal scroll")
    yield ()
