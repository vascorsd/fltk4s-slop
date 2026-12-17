// Ported from fltk-rs `fltk/examples/table.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/table.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/Table.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}

import fltk.{App, Draw, TableContext}
import fltk.effect.*
import harness.Check

/** fltk-rs examples/table.rs: a 30x26 table drawn cell by cell in drawCell
  * (a GUI-thread draw hook). No logic: the program is a resource.
  */
object Table extends harness.FpExample:
  def name    = "rs/table"
  def mirrors = Some("examples/upstream/src/main/scala/rs/Table.scala")

  /** What the hook drew, by context (GUI thread only). */
  final class Drawn { var counts = Map.empty[TableContext, Int] }

  final case class Ui(win: Window, table: Widget[fltk.Table], drawn: Drawn)

  private def drawHeader(txt: String, x: Int, y: Int, w: Int, h: Int): Unit =
    Draw.pushClip(x, y, w, h)
    Draw.drawBox(BoxType.ThinUpBox, x, y, w, h, Color.FrameDefault)
    Draw.setDrawColor(Color.Black)
    Draw.setFont(Font.Helvetica, 14)
    Draw.drawTextBox(txt, x, y, w, h, Align.Center)
    Draw.popClip()

  // The selected flag sets the color of the cell to a grayish color, otherwise white
  private def drawData(txt: String, x: Int, y: Int, w: Int, h: Int, selected: Boolean): Unit =
    Draw.pushClip(x, y, w, h)
    Draw.setDrawColor(if selected then Color.fromHex(0xd3d3d3) else Color.White)
    Draw.rectf(x, y, w, h)
    Draw.setDrawColor(Color.Gray0)
    Draw.setFont(Font.Helvetica, 14)
    Draw.drawTextBox(txt, x, y, w, h, Align.Center)
    Draw.rect(x, y, w, h)
    Draw.popClip()

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _     <- Resource.eval(gui.setScheme(Scheme.Gtk))
      built <- PortKit.built(gui) {
                 val wind  = fltk.Window().withSize(800, 600)
                 val table = fltk.Table().withSize(800 - 10, 600 - 10).centerOf(wind)
                 table.rows = 30
                 table.rowHeader = true
                 table.rowResize = true
                 table.cols = 26
                 table.colHeader = true
                 table.setColWidthAll(80)
                 table.colResize = true
                 table.end()
                 wind.makeResizable(true)
                 wind.end()
                 (wind, table)
               }
      (win, table) = built
      _     <- Resource.eval(win.show)
      drawn  = Drawn()
      // Called when the table is drawn then when it's redrawn due to events
      _     <- Resource.eval(gui.exec(table.drawCell { (t, ctx, row, col, x, y, w, h) =>
                 drawn.counts = drawn.counts.updated(ctx, drawn.counts.getOrElse(ctx, 0) + 1)
                 ctx match
                   case TableContext.StartPage => Draw.setFont(Font.Helvetica, 14)
                   case TableContext.ColHeader => drawHeader(s"${(col + 65).toChar}", x, y, w, h) // Column titles
                   case TableContext.RowHeader => drawHeader(s"${row + 1}", x, y, w, h)          // Row titles
                   case TableContext.Cell      => drawData(s"${row + col}", x, y, w, h, t.isSelected(row, col)) // Data in cells
                   case _                      => ()
               }))
      t     <- Resource.eval(gui.exec(gui.wrap(table)))
    yield Ui(win, t, drawn)

  def awaitDone(ui: Ui): IO[Unit] = ui.win.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    for
      r <- ui.table.exec { t =>
             (t.rows, t.cols, t.colWidth(5) == 80 && t.rowHeader && t.colHeader && t.colResize,
              t.findCell(TableContext.Cell, 0, 0), t.findCell(TableContext.Cell, 99, 0))
           }
      (rows, cols, setup, cell00, cell99) = r
      _ <- Check(rows == 30 && cols == 26, s"${rows}x$cols")
      _ <- Check(setup)
      _ <- Check(cell00.exists((_, _, cw, ch) => cw == 80 && ch > 0), s"cell 0,0 is $cell00")
      _ <- Check(cell99.isEmpty, "row 99 doesn't exist")
      s <- ui.table.exec { t =>
             t.setSelection(1, 1, 2, 3)
             (t.isSelected(2, 3) && !t.isSelected(0, 0), t.trySelection, t.getSelection)
           }
      _ <- Check(s._1)
      _ <- Check(s._2.contains((1, 1, 2, 3)), s"selection ${s._3}")
      d <- gui.exec { ui.table.core.redraw(); App.flush(); ui.drawn.counts }
      _ <- Check(d.getOrElse(TableContext.Cell, 0) > 0, s"no cell drawn: $d")
      _ <- Check(d.contains(TableContext.ColHeader) && d.contains(TableContext.RowHeader), s"headers: $d")
      _ <- Check(d.contains(TableContext.StartPage), s"no StartPage: $d")
    yield ()
