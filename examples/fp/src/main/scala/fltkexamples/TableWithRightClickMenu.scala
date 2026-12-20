// Ported from FLTK `examples/table-with-right-click-menu.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/table-with-right-click-menu.cxx
//   Copyright 2023 Greg Ercolano. Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltkexamples/TableWithRightClickMenu.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltkexamples

import cats.effect.{IO, Ref, Resource}

import fltk.effect.*
import fltk.{Draw, MenuFlag, Shortcut, TableContext}
import harness.{Check, Loop}

/** FLTK examples/table-with-right-click-menu.cxx: a 30x26 table; right-click
  * a cell or a column header for a context menu, built on the fly, whose
  * first (inactive) item names what was clicked.
  *
  * The table's callbacks are a stream of snapshots (context, row, col, the
  * mouse button and position); a [[Loop]] posts the menu for right clicks.
  * The menu is a resource that lives while it pops up (`gui.modal`). As in
  * the core version, the way to pop it up is a parameter, so the test can
  * run it without a real right click and a blocking popup.
  */
object TableWithRightClickMenu extends harness.FpExample:
  def name    = "fltkexamples/table_with_right_click_menu"
  def mirrors = Some("examples/upstream/src/main/scala/fltkexamples/TableWithRightClickMenu.scala")

  private val MaxRows = 30
  private val MaxCols = 26 // A-Z

  /** What the table's callback saw. */
  final case class Click(context: TableContext, row: Int, col: Int, button: Int, x: Int, y: Int)

  /** Pops the menu up; the label of the item picked, if any. */
  type Popup = Widget[fltk.MenuButton] => IO[Option[String]]

  // Draw the row/col headings: a dark thin upbox with the text inside.
  private def drawHeader(t: fltk.Table, s: String, x: Int, y: Int, w: Int, h: Int): Unit =
    Draw.clipped(x, y, w, h) {
      Draw.drawBox(BoxType.ThinUpBox, x, y, w, h, t.rowHeaderColor)
      Draw.setDrawColor(Color.Black)
      Draw.drawTextBox(s, x, y, w, h, Align.Center)
    }

  // Draw the cells
  private def drawCell(t: fltk.Table, s: String, x: Int, y: Int, w: Int, h: Int): Unit =
    Draw.clipped(x, y, w, h) {
      Draw.setDrawColor(Color.White); Draw.rectf(x, y, w, h)                         // Draw cell bg
      Draw.setDrawColor(Color.Gray0); Draw.drawTextBox(s, x, y, w, h, Align.Center) // Draw cell text
      Draw.setDrawColor(t.color); Draw.rect(x, y, w, h)                              // Draw box border
    }

  /** MyTable: the table, its options and its cell drawing. */
  private def myTable(x: Int, y: Int, w: Int, h: Int): fltk.Table =
    val t = fltk.Table(x, y, w, h)
    // Rows
    t.rows = MaxRows            // how many rows
    t.rowHeader = true          // enable row headers (along left)
    t.setRowHeightAll(20)       // default height of rows
    t.rowResize = false         // disable row resizing
    // Cols
    t.cols = MaxCols            // how many columns
    t.colHeader = true          // enable column headers (along top)
    t.setColWidthAll(80)        // default width of columns
    t.colResize = true          // enable column resizing
    t.end()                     // end the Fl_Table group
    // Fl_Table calls this function to draw each visible cell in the table.
    t.drawCell { (t, context, row, col, x, y, w, h) =>
      context match
        case TableContext.StartPage => Draw.setFont(Font.Helvetica, 16) // before page is drawn: set the font
        case TableContext.ColHeader => drawHeader(t, s"${('A' + col).toChar}", x, y, w, h) // "A", "B", "C", etc.
        case TableContext.RowHeader => drawHeader(t, f"$row%03d:", x, y, w, h)             // "001:", "002:", etc
        case TableContext.Cell      => drawCell(t, s"${('A' + col).toChar}$row", x, y, w, h)
        case _                      => ()
    }
    t

  final case class Ui(win: Widget[fltk.DoubleWindow], table: Widget[fltk.Table], chosen: Ref[IO, Vector[String]],
                      post: (TableContext, Int, Int, Int, Int, Popup) => IO[Unit], onClick: Click => IO[Unit], loop: Loop[Unit])

  def ui(gui: Gui): Resource[IO, Ui] =
    // Post context menu at x,y
    def postContextMenu(chosen: Ref[IO, Vector[String]])(context: TableContext, row: Int, col: Int, x: Int, y: Int, popup: Popup): IO[Unit] =
      context match
        case TableContext.ColHeader | TableContext.Cell =>
          // Create context sensitive menu label
          val s =
            if context == TableContext.Cell then s"Cell ${('A' + col).toChar}$row"
            else s"Column ${('A' + col).toChar}"
          // Post dynamically created context menu, get user's choice (the menu is gone after)
          Resource.make(gui.exec {
            val menu = fltk.Group.unparented(fltk.MenuButton(x, y, 80, 1))
            menu.addItem(s, Shortcut.None, MenuFlag.MenuDivider | MenuFlag.Inactive)
            menu.addItem("Item 1")
            menu.addItem("Item 2")
            gui.wrap(menu)
          })(m => m.exec(_.delete())).use(popup).flatMap {
            case Some(l) => IO.println(s"You chose '$l'") >> chosen.update(_ :+ l)
            case None    => IO.unit
          }
        case _ => IO.unit
    val realPopup: Popup = m => gui.modal(m.core.popup().flatMap(_.label))
    for
      chosen <- Resource.eval(Ref[IO].of(Vector.empty[String]))
      win    <- gui.window(fltk.DoubleWindow(900, 400, "Table Simple"))
      table  <- win.child(myTable(10, 10, 880, 380))
      _      <- Resource.eval(win.exec(_.resizable(table.core)) >> win.show)
      clicks <- table.subscribeCallbacks(t =>
                  Click(t.callbackContext, t.callbackRow, t.callbackCol, fltk.App.eventButton, fltk.App.eventX, fltk.App.eventY))
      post    = postContextMenu(chosen)
      // MyTable callback
      onClick = (c: Click) =>
                  if c.button == 3 then post(c.context, c.row, c.col, c.x, c.y, realPopup) else IO.unit // FL_RIGHT_MOUSE
      loop   <- Loop((), clicks)((_, c) => onClick(c))
    yield Ui(win, table, chosen, post, onClick, loop)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.loop.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      _     <- table.exec { t =>
                 assert(t.rows == MaxRows && t.cols == MaxCols && t.colWidth(25) == 80 && t.rowHeight(29) == 20)
                 assert(t.colResize && !t.rowResize)
               }
      // what a right click would show, and picking from it
      shown <- IO.ref(Vector.empty[(String, Boolean)])
      pick   = (i: Int) => ((m: Widget[fltk.MenuButton]) =>
                 m.exec(m => (m.items.flatMap(it => it.label.map(_ -> it.active)).toVector, m.at(i).flatMap(_.label)))
                   .flatMap((s, l) => shown.set(s).as(l))): Popup
      _     <- post(TableContext.Cell, 5, 2, 0, 0, pick(2))
      s     <- shown.get
      _     <- Check(s.take(3) == Vector("Cell C5" -> false, "Item 1" -> true, "Item 2" -> true), s"cell menu $s")
      _     <- post(TableContext.ColHeader, -1, 25, 0, 0, pick(1))
      s     <- shown.get
      _     <- Check(s.headOption.contains("Column Z" -> false), s"header menu $s")
      _     <- post(TableContext.Cell, 0, 0, 0, 0, _ => IO.none) // dismissed
      _     <- post(TableContext.RowHeader, 3, 0, 0, 0, _ => IO.raiseError(AssertionError("no menu on row headers")))
      c     <- chosen.get
      _     <- Check(c == Vector("Item 2", "Item 1"), s"chosen $c")
      // a callback with the left button posts nothing
      _     <- onClick(Click(TableContext.Cell, 1, 1, 1, 0, 0))
      c     <- chosen.get
      _     <- Check(c.size == 2, s"chosen $c")
    yield ()
