// Ported from FLTK `examples/table-spreadsheet.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/table-spreadsheet.cxx
//   Copyright 1998-2023 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltkexamples/TableSpreadsheet.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltkexamples

import cats.effect.{Deferred, IO, Resource}

import fltk.effect.*
import fltk.{App, CallbackTrigger, Cursor, Draw, Event, Key, TableContext}
import harness.{Check, Loop}

/** FLTK examples/table-spreadsheet.cxx: a 10x10 spreadsheet of integers with
  * a TOTAL row and column. Clicking a cell (or typing a digit, + or - or
  * Enter on it) moves a single yellow Int_Input over the cell to edit it;
  * Enter or clicking elsewhere stores the value and the totals follow.
  *
  * The values and the edit in progress are the state of a [[Loop]]; the
  * table's callbacks and the input's Enter are messages, snapshots of the
  * event (and of the input's text, which a finished edit stores). The steps
  * move, fill, show and hide the input, then hand the state to the cell
  * drawing (core code: drawing is synchronous) and redraw. The totals are
  * pure functions of the values.
  *
  * Deviation: the C++ passes the typed key to the input (`input->handle()`)
  * while the event is still FLTK's; a message is handled later, so here the
  * typed text replaces the input's selection (what a key press there does,
  * and what the core version's test does).
  */
object TableSpreadsheet extends harness.FpExample:
  def name    = "fltkexamples/table_spreadsheet"
  def mirrors = Some("examples/upstream/src/main/scala/fltkexamples/TableSpreadsheet.scala")

  private val MaxCols = 10
  private val MaxRows = 10

  /** @param editing the input is over cell (rowEdit, colEdit) */
  final case class State(values: Vector[Vector[Int]], rowEdit: Int, colEdit: Int, editing: Boolean):
    // the table has one more row and column: the totals
    def sumRows(c: Int): Int = (0 until MaxRows).map(r => values(r)(c)).sum // Return the sum of all rows in this column
    def sumCols(r: Int): Int = (0 until MaxCols).map(c => values(r)(c)).sum // Return the sum of all cols in this row
    def sumAll: Int          = values.map(_.sum).sum                        // Return the sum of all cells in table
    def set(r: Int, c: Int, v: Int): State = copy(values = values.updated(r, values(r).updated(c, v)))

  val init = State(Vector.tabulate(MaxRows, MaxCols)((r, c) => c + (r * MaxCols)), 0, 0, editing = false) // initialize cells

  enum Msg:
    /** The table's callback; `input` is the input's text at that moment. */
    case TableEvent(context: TableContext, r: Int, c: Int, event: Event, key: Key, text: String, input: String)
    /** Enter in the input. */
    case InputEnter(text: String)

  // C's atoi: optional sign and leading digits, 0 if none
  def atoi(s: String): Int =
    """^\s*([+-]?\d+)""".r.findFirstMatchIn(s).flatMap(_.group(1).toIntOption).getOrElse(0)

  final case class Ui(win: Widget[fltk.DoubleWindow], table: Widget[fltk.Table], input: Widget[fltk.IntInput],
                      msgs: Emitter[Msg], loop: Loop[State], quit: Deferred[IO, Unit])

  def ui(gui: Gui): Resource[IO, Ui] =
    var shown = init // GUI thread: the state the cells are drawn from

    def drawCell(table: fltk.Table, input: fltk.IntInput)(context: TableContext, r: Int, c: Int, x: Int, y: Int, ww: Int, hh: Int): Unit =
      val s = shown
      context match
        case TableContext.ColHeader => // table wants us to draw a column heading (C is column)
          Draw.setFont(Font.HelveticaBold, 14) // set font for heading to bold
          Draw.clipped(x, y, ww, hh) {         // clip region for text
            Draw.drawBox(BoxType.ThinUpBox, x, y, ww, hh, table.colHeaderColor)
            Draw.setDrawColor(Color.Black)
            // Last column? show 'TOTAL', else the column letter
            Draw.drawTextBox(if c == table.cols - 1 then "TOTAL" else s"${('A' + c).toChar}", x, y, ww, hh, Align.Center)
          }
        case TableContext.RowHeader => // table wants us to draw a row heading (R is row)
          Draw.setFont(Font.HelveticaBold, 14)
          Draw.clipped(x, y, ww, hh) {
            Draw.drawBox(BoxType.ThinUpBox, x, y, ww, hh, table.rowHeaderColor)
            Draw.setDrawColor(Color.Black)
            // Last row? Show 'Total', else the row number
            Draw.drawTextBox(if r == table.rows - 1 then "TOTAL" else s"${r + 1}", x, y, ww, hh, Align.Center)
          }
        case TableContext.Cell => // table wants us to draw a cell
          if r == s.rowEdit && c == s.colEdit && input.visible then () // dont draw for cell with input widget over it
          else
            // Background
            if c < table.cols - 1 && r < table.rows - 1 then
              Draw.drawBox(BoxType.ThinUpBox, x, y, ww, hh, if table.isSelected(r, c) then Color.Yellow else Color.White)
            else
              Draw.drawBox(BoxType.ThinUpBox, x, y, ww, hh,
                if table.isSelected(r, c) then Color(0xddffdd00) else Color(0xbbddbb00)) // money green
            // Text
            Draw.clipped(x + 3, y + 3, ww - 6, hh - 6) {
              Draw.setDrawColor(Color.Black)
              if c == table.cols - 1 || r == table.rows - 1 then // Last row or col? Show total
                Draw.setFont(Font.HelveticaBold, 14)             // ..in bold font
                val t =
                  if c == table.cols - 1 && r == table.rows - 1 then s.sumAll // Last row+col? Total all cells
                  else if c == table.cols - 1 then s.sumCols(r)               // Row subtotal
                  else s.sumRows(c)                                           // Col subtotal
                Draw.drawTextBox(t.toString, x + 3, y + 3, ww - 6, hh - 6, Align.Right)
              else // Not last row or col? Show cell contents
                Draw.setFont(Font.Helvetica, 14) // ..in regular font
                Draw.drawTextBox(s.values(r)(c).toString, x + 3, y + 3, ww - 6, hh - 6, Align.Right)
            }
        case TableContext.RcResize => // table resizing rows or columns
          if input.visible then
            val (cx, cy, cw, ch) = table.findCell(TableContext.Table, s.rowEdit, s.colEdit).getOrElse((0, 0, 0, 0))
            input.resize(cx, cy, cw, ch)
            table.initSizes()
        case _ => ()

    def step(table: Widget[fltk.Table], input: Widget[fltk.IntInput], quit: Deferred[IO, Unit])(s: State, msg: Msg): IO[State] =
      // Apply value from input widget to values[row][col] array and hide (done editing)
      def setValueHide(s: State, text: String): IO[State] =
        gui.exec {
          input.core.hide()
          table.core.window.foreach(_.setCursor(Cursor.Default)) // XXX: if we don't do this, cursor can disappear!
        }.as(s.set(s.rowEdit, s.colEdit, atoi(text)).copy(editing = false))
      // Start editing a new cell: move the input over it, preloaded with the
      // cell's value, all selected, focused
      def startEditing(s: State, r: Int, c: Int): IO[State] =
        gui.exec {
          val (t, in) = (table.core, input.core)
          t.setSelection(r, c, r, c) // Clear any previous multicell selection
          val (cx, cy, cw, ch) = t.findCell(TableContext.Cell, r, c).getOrElse((0, 0, 0, 0)) // Find X/Y/W/H of cell
          in.resize(cx, cy, cw, ch)
          val v = s.values(r)(c).toString
          in.value = v
          in.position = 0; in.mark = v.length // Select entire input field
          in.show()
          in.takeFocus()
        }.as(s.copy(rowEdit = r, colEdit = c, editing = true))
      // Tell the input widget it's done editing, and to 'hide'
      def doneEditing(s: State, text: String): IO[State] =
        if s.editing then setValueHide(s, text).map(_.copy(rowEdit = 0, colEdit = 0)) else IO.pure(s)
      def passKey(text: String): IO[Unit] =
        input.exec(in => in.replace(in.position min in.mark, in.position max in.mark, text))
      val isTotal = (r: Int, c: Int) => r == MaxRows || c == MaxCols

      val next: IO[State] = msg match
        case Msg.InputEnter(text) => setValueHide(s, text)
        case Msg.TableEvent(context, r, c, event, key, text, typed) =>
          context match
            case TableContext.Cell => // A table event occurred on a cell
              event match
                case Event.Push => // mouse click?
                  doneEditing(s, typed).flatMap(s => if !isTotal(r, c) then startEditing(s, r, c) else IO.pure(s))
                case Event.KeyDown if key == Key.Escape => quit.complete(()).as(s) // ESC closes app
                case Event.KeyDown => // key press in table?
                  doneEditing(s, typed).flatMap { s =>
                    if isTotal(r, c) then IO.pure(s) // no editing of totals column
                    else text.headOption match
                      case Some('0' | '1' | '2' | '3' | '4' | '5' | '6' | '7' | '8' | '9' | '+' | '-') =>
                        startEditing(s, r, c) <* passKey(text.take(1)) // start new edit, pass typed char to input
                      case Some('\r' | '\n') => startEditing(s, r, c) // let enter key edit the cell
                      case _                 => IO.pure(s)
                  }
                case _ => IO.pure(s)
            case TableContext.Table | TableContext.RowHeader | TableContext.ColHeader =>
              doneEditing(s, typed) // done editing, hide
            case _ => IO.pure(s)
      next.flatTap(s => table.exec { t => shown = s; t.redraw() })

    for
      quit  <- Resource.eval(Deferred[IO, Unit])
      msgs  <- Emitter[Msg]
      win   <- gui.window(fltk.DoubleWindow(862, 322, "Table Spreadsheet"))
      table <- win.child {
                 val t = fltk.Table(10, 10, 862 - 20, 322 - 20)
                 t.when = CallbackTrigger.NotChanged | t.when
                 t
               }
      // single instance of Fl_Int_Input widget (inside the table, like the C++ one)
      input <- table.child {
                 val in = fltk.IntInput((862 - 20) / 2, (322 - 20) / 2, 0, 0)
                 in.hide()                                // hide until needed
                 in.when = CallbackTrigger.EnterKeyAlways // callback triggered when user hits Enter
                 in.maximumSize = 5
                 in.color = Color.Yellow                  // yellow to standout during editing
                 in
               }
      _     <- Resource.eval(gui.exec {
                 val t = table.core
                 t.setSelection(0, 0, 0, 0)
                 t.drawCell((_, context, r, c, x, y, w, h) => drawCell(t, input.core)(context, r, c, x, y, w, h))
                 t.tabCellNav = true // enable tab navigation of table cells (instead of fltk widgets)
                 t.tooltip = "Use keyboard to navigate cells:\n" + "Arrow keys or Tab/Shift-Tab"
                 // Table rows
                 t.rowHeader = true
                 t.rowHeaderWidth = 70
                 t.rowResize = true
                 t.rows = MaxRows + 1 // +1: leaves room for 'total row'
                 t.setRowHeightAll(25)
                 // Table cols
                 t.colHeader = true
                 t.colHeaderHeight = 25
                 t.colResize = true
                 t.cols = MaxCols + 1 // +1: leaves room for 'total column'
                 t.setColWidthAll(70)
                 win.core.resizable(t)
               })
      _     <- Resource.eval(win.show)
      evts  <- table.subscribeCallbacks(t => Msg.TableEvent(t.callbackContext, t.callbackRow, t.callbackCol, App.event,
                 App.eventKey, App.eventText, input.core.value))
      enter <- input.subscribeCallbacks(in => Msg.InputEnter(in.value))
      loop  <- Loop(init, evts.merge(enter).merge(msgs.stream))(step(table, input, quit))
    yield Ui(win, table, input, msgs, loop, quit)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(IO.race(ui.win.closeRequested, ui.quit.get), ui.loop.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    // a table event, as its callback snapshot would be
    def on(context: TableContext, r: Int, c: Int, event: Event, key: Key = Key.None, text: String = ""): IO[State] =
      loop.after(input.exec(in => msgs.emit(Msg.TableEvent(context, r, c, event, key, text, in.value))))
    def inputAt = input.exec(in => (in.visible, in.value, (in.x, in.y, in.w, in.h), Set(in.position, in.mark)))
    for
      _ <- gui.exec {
             val (t, in) = (table.core, input.core)
             assert(t.rows == 11 && t.cols == 11 && t.colWidth(10) == 70 && t.rowHeight(10) == 25)
             assert(in.parentWidget.exists(_.isGroup) && !in.visible && in.maximumSize == 5)
           }
      // initial values c + r*10 and totals
      s <- loop.state
      _ <- Check(s.values(2)(3) == 23 && s.sumCols(2) == 245 && s.sumRows(3) == 480 && s.sumAll == 4950,
             s"totals ${(s.sumCols(2), s.sumRows(3), s.sumAll)}")
      // click cell (2,3): the input appears over it, preloaded and all selected
      _ <- on(TableContext.Cell, 2, 3, Event.Push)
      i <- inputAt
      c <- table.exec(_.findCell(TableContext.Cell, 2, 3).get)
      _ <- Check(i._1 && i._3 == c, s"input at ${i._3}")
      _ <- Check(i._2 == "23" && i._4 == Set(0, 2), s"input '${i._2}' ${i._4}")
      _ <- table.exec(t => assert(t.getSelection == (2, 3, 2, 3), s"selection ${t.getSelection}"))
      // type 100 and press Enter (the input's callback)
      s <- loop.after(input.exec { in => in.value = "100"; in.doCallback() })
      i <- inputAt
      _ <- Check(s.values(2)(3) == 100 && !i._1, s"cell ${s.values(2)(3)}")
      _ <- Check(s.sumCols(2) == 322 && s.sumRows(3) == 557 && s.sumAll == 5027, s"totals ${(s.sumCols(2), s.sumRows(3), s.sumAll)}")
      // clicks on totals don't edit
      _ <- on(TableContext.Cell, 10, 4, Event.Push)
      _ <- on(TableContext.Cell, 4, 10, Event.Push)
      i <- inputAt
      _ <- Check(!i._1)
      // typing '7' on cell (5,6): starts editing, the key replaces the selected text
      s <- on(TableContext.Cell, 5, 6, Event.KeyDown, Key('7'.toInt), "7")
      i <- inputAt
      _ <- Check(i._1 && i._2 == "7" && (s.rowEdit, s.colEdit) == (5, 6), s"typed '${i._2}'")
      // clicking a header finishes the edit
      s <- on(TableContext.ColHeader, -1, 2, Event.Push)
      i <- inputAt
      _ <- Check(!i._1 && s.values(5)(6) == 7 && (s.rowEdit, s.colEdit) == (0, 0))
      // Enter on a cell edits it; clicking another cell stores the value
      _ <- on(TableContext.Cell, 0, 0, Event.KeyDown, Key.Enter, "\r")
      i <- inputAt
      _ <- Check(i._1 && i._2 == "0")
      _ <- input.setValue("-12")
      s <- on(TableContext.Cell, 9, 9, Event.Push)
      i <- inputAt
      _ <- Check(s.values(0)(0) == -12 && i._1 && i._2 == "99" && (s.rowEdit, s.colEdit) == (9, 9))
      s <- on(TableContext.Table, -1, -1, Event.Push)
      i <- inputAt
      _ <- Check(!i._1 && s.values(9)(9) == 99)
      _ <- Check(s.sumAll == 5027 - 49 - 12, s"sum ${s.sumAll}")
      // other keys on a cell, and keys on totals, don't edit
      _ <- on(TableContext.Cell, 1, 1, Event.KeyDown, Key('a'.toInt), "a")
      _ <- on(TableContext.Cell, 10, 1, Event.KeyDown, Key('5'.toInt), "5")
      i <- inputAt
      _ <- Check(!i._1)
      _ <- table.redraw
    yield ()
