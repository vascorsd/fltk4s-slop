// Ported from FLTK `examples/table-with-right-column-stretch-fit.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/table-with-right-column-stretch-fit.cxx
//   Copyright 2010, 2019 Greg Ercolano. Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltkexamples/TableWithRightColumnStretchFit.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltkexamples

import cats.effect.{IO, Resource}
import cats.syntax.all.*

import fltk.effect.*
import fltk.{App, Draw, TableContext}
import harness.{Check, Mvu}

/** FLTK examples/table-with-right-column-stretch-fit.cxx: a two-column table
  * whose right column always stretches to the table's right edge, so no
  * horizontal scrollbar shows: on resize, and when "+ Row"/"- Row" make the
  * vertical scrollbar come and go.
  *
  * The row count is the model ("+ Row"/"- Row" are messages); the view sets
  * it and fits the column. The fitting itself is core code, shared with the
  * table's resize hook (which FLTK runs synchronously while resizing). As in
  * the core version, the data area's right edge (Fl_Table's protected
  * `tox + tow`) is computed the way Fl_Table::recalc_dimensions() does it.
  */
object TableWithRightColumnStretchFit extends harness.FpExample:
  def name    = "fltkexamples/table_with_right_column_stretch_fit"
  def mirrors = Some("examples/upstream/src/main/scala/fltkexamples/TableWithRightColumnStretchFit.scala")

  // Draw the row/col headings
  //    Make this a dark thin upbox with the text inside.
  private def drawHeader(t: fltk.Table, s: String, x: Int, y: Int, w: Int, h: Int): Unit =
    Draw.clipped(x, y, w, h) {
      Draw.drawBox(BoxType.ThinUpBox, x, y, w, h, t.rowHeaderColor)
      Draw.setDrawColor(Color.Black)
      Draw.drawTextBox(s, x, y, w, h, Align.Left)
    }

  // Draw the cell data
  //    Dark gray text on white background with subtle border
  private def drawData(t: fltk.Table, s: String, x: Int, y: Int, w: Int, h: Int): Unit =
    Draw.clipped(x, y, w, h) {
      // Draw cell bg
      Draw.setDrawColor(Color.White); Draw.rectf(x, y, w, h)
      // Draw cell data
      Draw.setDrawColor(Color.Gray0); Draw.drawTextBox(s, x, y, w, h, Align.Left)
      // Draw box border
      Draw.setDrawColor(t.color); Draw.rect(x, y, w, h)
    }

  /** Fl_Table's `tox + tow`: the right edge of the data area, inside the
    * box and left of the vertical scrollbar when it shows.
    */
  private def dataRight(t: fltk.Table): Int =
    val b      = t.box
    val inner  = t.x + b.dx + t.w - b.dw
    val scroll = if t.scrollbarSize != 0 then t.scrollbarSize else App.scrollbarSize
    if t.scrollbar.visible then inner - scroll else inner

  // Fix the right column's size to precisely match width of window
  private def fixColumnSize(t: fltk.Table): Unit =
    if t.rows == 0 then return                                   // early exit if no rows to work with
    t.findCell(TableContext.Cell, 0, 1).foreach { (x, _, w, _) => // get xywh of right column cell in first row
      val off  = (x + w) - dataRight(t)                          // we just need X pos and width. Compute offset from table's outer size
      val oldw = t.colWidth(1)                                   // save old col width
      t.setColWidth(1, oldw - off)                               // set new column width based on offset for perfect fit
    }

  /** MyTable: the table, its options, its cell drawing and its resize handling. */
  private def myTable(x: Int, y: Int, w: Int, h: Int): fltk.Table =
    val t = fltk.Table(x, y, w, h)
    // Rows
    t.rows = 10              // how many rows
    t.rowHeader = false      // disable row headers (along left)
    t.setRowHeightAll(20)    // default height of rows
    t.rowResize = false      // disable interactive row resizing
    // Cols
    t.cols = 2               // how many columns
    t.colHeader = true       // enable column headers (along top)
    t.setColWidth(0, 50)     // fixed width for left column
    t.setColWidth(1, 300)    // fixed width for right column (changed later by FixColumnSize()..)
    t.colResize = false      // disable interactive column resizing
    t.end()                  // end the Fl_Table group
    // Handle drawing table's cells
    t.drawCell { (t, context, row, col, x, y, w, h) =>
      context match
        case TableContext.StartPage => Draw.setFont(Font.Helvetica, 14) // set the font for our drawing operations
        case TableContext.ColHeader =>                                  // Draw column headers
          col match
            case 0 => drawHeader(t, " #Id", x, y, w, h)
            case 1 => drawHeader(t, " Date / Time", x, y, w, h)
            case _ => ()
        case TableContext.RowHeader => ()                               // Draw row headers
        case TableContext.Cell =>                                       // Draw data in cells
          col match
            case 0 => drawData(t, s" #$row", x, y, w, h)
            case 1 => drawData(t, s" 2017-01-02 / 09:20:25.$row", x, y, w, h)
            case _ => ()
        case _ => ()
    }
    fixColumnSize(t)         // apply our auto-column-sizing behavior
    // Handle window resizing: after letting window resize, fix our right most column
    t.resizeCallback((t, _, _, _, _) => fixColumnSize(t))
    t

  enum Msg:
    case More, Less

  def update(rows: Int, msg: Msg): Int = msg match
    case Msg.More => rows + 1
    case Msg.Less => if rows > 0 then rows - 1 else rows

  final case class Ui(win: Widget[fltk.DoubleWindow], table: Widget[fltk.Table], more: Button, less: Button, mvu: Mvu[Int])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      win   <- gui.window(fltk.DoubleWindow(500, 400, "Table With Right Column Stretch Fit"))
      table <- win.child(myTable(10, 10, 500 - 20, 340))
      more  <- win.button(10, 360, 100, 25, "+ Row")
      less  <- win.button(220, 360, 100, 25, "- Row")
      _     <- Resource.eval(win.exec(_.resizable(table.core)) >> win.show)
      mores <- more.subscribeCallbacks(_ => Msg.More)
      lesss <- less.subscribeCallbacks(_ => Msg.Less)
      rows  <- Resource.eval(table.exec(_.rows))
      mvu   <- Mvu(rows, mores.merge(lesss))(update) {
                 case (None, _)    => IO.unit
                 case (Some(_), n) => table.exec { t => t.rows = n; fixColumnSize(t) }
               }
    yield Ui(win, table, more, less, mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.mvu.failed).void

  /** The right column ends at `edge` and no horizontal scrollbar shows. The
    * edges are worked out by hand, not with dataRight: the table's x + w less
    * 1 px of its thin down frame, less the 16 px vertical scrollbar if shown.
    */
  private def checkFit(table: fltk.Table, when: String, edge: Int): Unit =
    val Some((x, _, w, _)) = table.findCell(TableContext.Cell, 0, 1): @unchecked
    assert(x + w == edge, s"$when: right column ends at ${x + w}, expected $edge")
    assert(!table.hscrollbar.visible, s"$when: horizontal scrollbar shows")

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    def clicks(b: Button, n: Int) = mvu.after(b.click).replicateA_(n)
    for
      _    <- table.exec { t =>
                assert(t.rows == 10 && !t.scrollbar.visible, s"rows ${t.rows}, vscrollbar ${t.scrollbar.visible}")
                checkFit(t, "at start", 10 + 480 - 1)
              }
      wide <- table.exec(_.colWidth(1))
      // enough rows for a vertical scrollbar: the column narrows by its width
      _    <- clicks(more, 10)
      _    <- table.exec { t =>
                assert(t.rows == 20 && t.scrollbar.visible, s"rows ${t.rows}, vscrollbar ${t.scrollbar.visible}")
                checkFit(t, "with 20 rows", 10 + 480 - 1 - 16)
                assert(t.colWidth(1) < wide, s"column ${t.colWidth(1)} didn't narrow from $wide")
              }
      // and back
      _    <- clicks(less, 10)
      _    <- table.exec(t => assert(t.rows == 10 && !t.scrollbar.visible && t.colWidth(1) == wide, s"back to 10 rows: ${t.colWidth(1)}"))
      // resizing the window stretches the column with it
      _    <- gui.exec {
                val (w, t) = (win.core, table.core)
                w.resize(w.x, w.y, 700, 400)
                assert(t.w == 680, s"table w ${t.w}")
                checkFit(t, "after resize", 10 + 680 - 1)
                assert(t.colWidth(1) == wide + 200, s"column ${t.colWidth(1)}, expected ${wide + 200}")
              }
      // no rows: nothing to fit, and no crash
      _    <- clicks(less, 11)
      _    <- table.exec(t => assert(t.rows == 0))
      _    <- clicks(more, 10) // back to the start (and for the screenshot)
      _    <- table.exec(checkFit(_, "10 rows again", 10 + 680 - 1))
    yield ()
