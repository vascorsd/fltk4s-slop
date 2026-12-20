// Ported from fltk-rs `fltk/examples/spreadsheet.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/spreadsheet.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/Spreadsheet.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}
import cats.syntax.all.*

import fltk.{App, Draw, Key, TableContext}
import fltk.effect.*
import harness.{Check, Mvu}

/** fltk-rs examples/spreadsheet.rs: a table whose cells are edited with an
  * Input moved over the selected cell; Enter stores the value.
  *
  * The cells' text is an immutable model; the view hands it to the table's
  * drawCell hook. Clicking a cell (the table takes Event.Released) opens the
  * editor on it, Enter (the window takes that KeyDown) commits the input's
  * text. As in the core version, the hook records the selected cell's
  * geometry while drawing, and the click reads it.
  *
  * Deviation: upstream stores the input's text on every Enter, so an Enter
  * with no cell being edited (the input hidden) writes "" into the last
  * edited cell. Here Enter commits only while a cell is being edited.
  */
object Spreadsheet extends harness.FpExample:
  def name    = "rs/spreadsheet"
  def mirrors = Some("examples/upstream/src/main/scala/rs/Spreadsheet.scala")

  val Rows = 28
  val Cols = 26

  // Needed to store cell information during the drawCell call (GUI thread only)
  final case class Cell(row: Int, col: Int, x: Int, y: Int, w: Int, h: Int)
  final class DrawState:
    var cell = Cell(0, 0, 0, 0, 0, 0)
    var data = Vector.fill(Rows, Cols)("")

  // ---- model / update ------------------------------------------------------------
  /** @param edits   bumped by every click on a cell (the editor is placed again)
    * @param commits bumped by every Enter (the editor is cleared and hidden)
    */
  final case class Model(data: Vector[Vector[String]], editing: Option[Cell], edits: Int, commits: Int)

  enum Msg:
    case Edit(cell: Cell)
    /** Enter: store the input's text into the cell the table last captured. */
    case Commit(text: String, cell: Cell)
    case OtherKey

  def update(m: Model, msg: Msg): Model = msg match
    case Msg.Edit(c) => m.copy(editing = Some(c), edits = m.edits + 1)
    case Msg.Commit(text, c) if m.editing.isDefined =>
      m.copy(data = m.data.updated(c.row, m.data(c.row).updated(c.col, text)), editing = None, commits = m.commits + 1)
    case Msg.Commit(_, _) => m // nothing is being edited: the input is hidden
    case Msg.OtherKey => m

  final case class Ui(win: Window, table: Widget[fltk.Table], inp: Input, st: DrawState, inbox: Emitter[Msg], mvu: Mvu[Model])

  private def drawHeader(txt: String, x: Int, y: Int, w: Int, h: Int): Unit =
    Draw.clipped(x, y, w, h) {
      Draw.drawBox(BoxType.ThinUpBox, x, y, w, h, Color.FrameDefault)
      Draw.setDrawColor(Color.Black)
      Draw.setFont(Font.Helvetica, 14)
      Draw.drawTextBox(txt, x, y, w, h, Align.Center)
    }

  // The selected flag sets the color of the cell to a grayish color, otherwise white
  private def drawData(txt: String, x: Int, y: Int, w: Int, h: Int, selected: Boolean): Unit =
    Draw.clipped(x, y, w, h) {
      Draw.setDrawColor(if selected then Color.fromHex(0xd3d3d3) else Color.White)
      Draw.rectf(x, y, w, h)
      Draw.setDrawColor(Color.Gray0)
      Draw.setFont(Font.Helvetica, 14)
      Draw.drawTextBox(txt, x, y, w, h, Align.Center)
      Draw.rect(x, y, w, h)
    }

  def view(inp: Input, st: DrawState)(prev: Option[Model], m: Model): IO[Unit] =
    inp.gui.exec {
      st.data = m.data
      val i = inp.core
      if prev.exists(_.commits != m.commits) then
        i.value = ""
        i.hide()
      if prev.exists(_.edits != m.edits) then
        m.editing.foreach { c =>
          i.resize(c.x, c.y, c.w, c.h)
          i.value = m.data(c.row)(c.col)
          i.show()
          i.takeFocus()
          i.redraw()
        }
    }

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _      <- Resource.eval(gui.setScheme(Scheme.Gtk))
      st      = DrawState()
      built  <- PortKit.built(gui) {
                  val wind = fltk.Window().withSize(800, 600)
                  // We need an input widget
                  val inp = fltk.Input()
                  inp.hide()
                  val table = fltk.Table().withSize(800 - 10, 600 - 10).centerOfParent()
                  table.rows = Rows
                  table.rowHeader = true
                  table.rowResize = true
                  table.cols = Cols
                  table.colHeader = true
                  table.setColWidthAll(80)
                  table.colResize = true
                  table.end()
                  // Called when the table is drawn then when it's redrawn due to events
                  table.drawCell { (t, ctx, row, col, x, y, w, h) =>
                    ctx match
                      case TableContext.StartPage => Draw.setFont(Font.Helvetica, 14)
                      case TableContext.ColHeader => drawHeader(s"${(col + 65).toChar}", x, y, w, h) // Column titles
                      case TableContext.RowHeader => drawHeader(s"${row + 1}", x, y, w, h)          // Row titles
                      case TableContext.Cell =>
                        if t.isSelected(row, col) then st.cell = Cell(row, col, x, y, w, h) // Captures the cell information
                        drawData(st.data(row)(col), x, y, w, h, t.isSelected(row, col))
                      case _ => ()
                  }
                  wind.makeResizable(true)
                  wind.end()
                  (wind, (gui.wrap(table), gui.wrap(inp)))
                }
      (win, (table, inp)) = built
      _      <- Resource.eval(win.show)
      // Event.Push happens before the focus is moved, thus giving the
      // previous coordinates. Event.Released gives an accurate position.
      clicks <- table.subscribeHandledEvents((_, e) => Option.when(e.event == Event.Released)(Msg.Edit(st.cell)))(_ => true)
      keys   <- win.subscribeHandledEvents { (_, e) =>
                  Option.when(e.event == Event.KeyDown) {
                    if e.key == Key.Enter then Msg.Commit(inp.core.value, st.cell) else Msg.OtherKey
                  }
                }(_ != Msg.OtherKey) // Enter is taken, other keys go on to the widgets
      inbox  <- Emitter[Msg]
      // other keys redraw the table
      keyMsgs = keys.evalFilter(k => if k == Msg.OtherKey then table.redraw.as(false) else IO.pure(true))
      mvu    <- Mvu(Model(Vector.fill(Rows, Cols)(""), None, 0, 0), clicks.merge(keyMsgs).merge(inbox.stream))(update)(view(inp, st))
    yield Ui(win, table, inp, st, inbox, mvu)

  def awaitDone(ui: Ui): IO[Unit] =
    // Close only when the close button is clicked (not with Escape)
    val closeButton = ui.win.callbacks(_ => App.event == Event.Close).filter(identity).head.compile.drain
    IO.race(closeButton, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      c <- gui.exec {
             val t = table.core
             t.setSelection(2, 3, 2, 3)
             t.redraw()
             App.flush() // drawCell captures the selected cell
             st.cell
           }
      _ <- Check((c.row, c.col) == (2, 3), s"captured ${(c.row, c.col)}")
      _ <- mvu.after(table.exec(_.handleEvent(Event.Released)).void) // the user clicked the cell
      r <- gui.exec {
             val i = inp.core
             (table.core.findCell(TableContext.Cell, 2, 3), i.visible, (i.x, i.y, i.w, i.h))
           }
      (cell, visible, at) = r
      _ <- Check(cell.contains(at) && visible, s"input at $at, cell $cell")
      _ <- inp.setValue("42")
      // what Enter does: commit the input's text
      m <- (inp.value, gui.exec(st.cell)).tupled.flatMap((v, c) => mvu.after(inbox.send(Msg.Commit(v, c))))
      s <- gui.exec((inp.core.visible, inp.core.value))
      _ <- Check(m.data(2)(3) == "42" && !s._1 && s._2 == "", s"cell '${m.data(2)(3)}', input $s")
      // Enter again, with the input hidden: the cell keeps its value
      m <- (inp.value, gui.exec(st.cell)).tupled.flatMap((v, c) => mvu.after(inbox.send(Msg.Commit(v, c))))
      _ <- Check(m.data(2)(3) == "42", s"cell '${m.data(2)(3)}' after a second Enter")
    yield ()
