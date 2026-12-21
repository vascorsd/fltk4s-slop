package fltk

import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.ops.{Raw, TableOps}
import fltk.sys.{table as sysTable, Fl_Table_Row, Fl_Widget}

/** Cell grids (Rust's `TableExt`): Table, TableRow.
  *
  * A table draws nothing itself: you draw each cell, header and the page
  * start/end in a [[TableExt.drawCell]] hook, which FLTK calls with a
  * [[TableContext]] telling what to draw. Rows and columns are numbered from 0.
  *
  * A table is also a group: widgets created between its creation and `end()`
  * go inside it (see `findCell` to place them on cells).
  */
trait TableExt extends GroupExt:
  private[fltk] def tableOps: TableOps

  private var cellDrawer: ((TableContext, Int, Int, Int, Int, Int, Int) => Unit) | Null = null

  /** The box drawn around the cells (FLTK's `table_box`, Rust's `table_frame`). */
  final def tableBox: BoxType = BoxType(tableOps.table_box(p))
  final def tableBox_=(b: BoxType): Unit = tableOps.set_table_box(p, b.code)
  final def rows: Int = tableOps.rows(p)
  final def rows_=(n: Int): Unit = tableOps.set_rows(p, n)
  final def cols: Int = tableOps.cols(p)
  final def cols_=(n: Int): Unit = tableOps.set_cols(p, n)

  /** (topRow, bottomRow, leftCol, rightCol) of the cells in view, in that
    * order: FLTK's `visible_cells(r1, r2, c1, c2)` (FL/Fl_Table.H).
    */
  final def visibleCells: (Int, Int, Int, Int) = quad(tableOps.visible_cells(p, _, _, _, _))
  /** [[visibleCells]], None if FLTK reports none (-1s). */
  final def tryVisibleCells: Option[(Int, Int, Int, Int)] =
    Some(visibleCells).filter { case (a, b, c, d) => a >= 0 && b >= 0 && c >= 0 && d >= 0 }
  /** True while the user drags a row/column border. */
  final def isInteractiveResize: Boolean = tableOps.is_interactive_resize(p) != 0

  // --- resizing & headers --------------------------------------------------------
  final def rowResize: Boolean = tableOps.row_resize(p) != 0
  final def rowResize_=(on: Boolean): Unit = tableOps.set_row_resize(p, if on then 1 else 0)
  final def colResize: Boolean = tableOps.col_resize(p) != 0
  final def colResize_=(on: Boolean): Unit = tableOps.set_col_resize(p, if on then 1 else 0)
  final def colResizeMin: Int = tableOps.col_resize_min(p)
  final def colResizeMin_=(v: Int): Unit = tableOps.set_col_resize_min(p, v)
  final def rowResizeMin: Int = tableOps.row_resize_min(p)
  final def rowResizeMin_=(v: Int): Unit = tableOps.set_row_resize_min(p, v)
  final def rowHeader: Boolean = tableOps.row_header(p) != 0
  final def rowHeader_=(on: Boolean): Unit = tableOps.set_row_header(p, if on then 1 else 0)
  final def colHeader: Boolean = tableOps.col_header(p) != 0
  final def colHeader_=(on: Boolean): Unit = tableOps.set_col_header(p, if on then 1 else 0)
  final def colHeaderHeight: Int = tableOps.col_header_height(p)
  final def colHeaderHeight_=(h: Int): Unit = tableOps.set_col_header_height(p, h)
  final def rowHeaderWidth: Int = tableOps.row_header_width(p)
  final def rowHeaderWidth_=(w: Int): Unit = tableOps.set_row_header_width(p, w)
  final def rowHeaderColor: Color = Color(tableOps.row_header_color(p).toInt)
  final def rowHeaderColor_=(c: Color): Unit = tableOps.set_row_header_color(p, c.code.toUInt)
  final def colHeaderColor: Color = Color(tableOps.col_header_color(p).toInt)
  final def colHeaderColor_=(c: Color): Unit = tableOps.set_col_header_color(p, c.code.toUInt)

  // --- sizes & scrolling ---------------------------------------------------------
  final def rowHeight(row: Int): Int = tableOps.row_height(p, row)
  final def setRowHeight(row: Int, h: Int): Unit = tableOps.set_row_height(p, row, h)
  final def colWidth(col: Int): Int = tableOps.col_width(p, col)
  final def setColWidth(col: Int, w: Int): Unit = tableOps.set_col_width(p, col, w)
  /** Sets every row's height. Each row that changes makes FLTK add up all the row heights, so on a
    * big table this takes time proportional to rows² (a million rows never finish). New rows copy
    * the last row's height: set it on one row, then raise `rows` (docs/FINDINGS.md §14).
    */
  final def setRowHeightAll(h: Int): Unit = tableOps.set_row_height_all(p, h)
  final def setColWidthAll(w: Int): Unit = tableOps.set_col_width_all(p, w)
  /** The row scrolled to the top; setting it scrolls. */
  final def rowPosition: Int = tableOps.row_position(p)
  final def rowPosition_=(row: Int): Unit = tableOps.set_row_position(p, row)
  final def colPosition: Int = tableOps.col_position(p)
  final def colPosition_=(col: Int): Unit = tableOps.set_col_position(p, col)
  final def topRow: Int = tableOps.top_row(p)
  final def topRow_=(row: Int): Unit = tableOps.set_top_row(p, row)
  /** Scrollbar width; 0 = FLTK's global default. */
  final def scrollbarSize: Int = tableOps.scrollbar_size(p)
  final def scrollbarSize_=(s: Int): Unit = tableOps.set_scrollbar_size(p, s)
  /** Whether Tab moves between cells. */
  final def tabCellNav: Boolean = tableOps.tab_cell_nav(p) != 0
  final def tabCellNav_=(on: Boolean): Unit = tableOps.set_tab_cell_nav(p, if on then 1 else 0)
  final def scrollbar: Scrollbar  = BrowserExt.scrollbarOf(tableOps.scrollbar(p))
  final def hscrollbar: Scrollbar = BrowserExt.scrollbarOf(tableOps.hscrollbar(p))
  /** The internal Scroll holding the cells (and the table's child widgets). */
  final def scroll: Option[Scroll] = Widget.fromRaw(tableOps.scroll(p)).collect { case s: Scroll => s }

  // --- selection -----------------------------------------------------------------
  final def isSelected(row: Int, col: Int): Boolean = tableOps.is_selected(p, row, col) != 0
  /** (rowTop, colLeft, rowBottom, colRight); -1s when nothing is selected. */
  final def getSelection: (Int, Int, Int, Int) = quad(tableOps.get_selection(p, _, _, _, _))
  final def trySelection: Option[(Int, Int, Int, Int)] = getSelection match
    case (a, b, c, d) if a < 0 && b < 0 && c >= 0 && d >= 0 => Some((0, 0, c, d))
    case s @ (a, b, c, d) if a >= 0 && b >= 0 && c >= 0 && d >= 0 => Some(s)
    case _ => None
  final def setSelection(rowTop: Int, colLeft: Int, rowBottom: Int, colRight: Int): Unit =
    tableOps.set_selection(p, rowTop, colLeft, rowBottom, colRight)
  final def unsetSelection(): Unit = setSelection(-1, -1, -1, -1)
  /** Moves the cell cursor (and the selection, extended if `shiftSelect`). False if out of range. */
  final def moveCursor(row: Int, col: Int, shiftSelect: Boolean = false): Boolean =
    tableOps.move_cursor_with_shiftselect(p, row, col, if shiftSelect then 1 else 0) != 0

  // --- callbacks ----------------------------------------------------------------
  /** In the table's callback: the row, column and context that triggered it. */
  final def callbackRow: Int = tableOps.callback_row(p)
  final def callbackCol: Int = tableOps.callback_col(p)
  final def callbackContext: TableContext = TableContext(tableOps.callback_context(p))

  /** Where a cell (or header, with that context) is: (x, y, w, h), None if
    * the row/column doesn't exist.
    */
  final def findCell(ctx: TableContext, row: Int, col: Int): Option[(Int, Int, Int, Int)] =
    val q = p
    Zone {
      val a = alloc[CInt](4)
      if tableOps.find_cell(q, ctx.code, row, col, a, a + 1, a + 2, a + 3) == 0 then Some((a(0), a(1), a(2), a(3)))
      else None
    }
  /** What's under the mouse: (context, row, col, resize flag), None if nothing. */
  final def cursor2rowcol: Option[(TableContext, Int, Int, TableResizeFlag)] =
    val q = p
    Zone {
      val a   = alloc[CInt](3)
      val ctx = tableOps.cursor2rowcol(q, a, a + 1, a + 2)
      if ctx == 0 then None else Some((TableContext(ctx), a(0), a(1), TableResizeFlag(a(2))))
    }

  private[fltk] final def setDrawCellFn(f: (TableContext, Int, Int, Int, Int, Int, Int) => Unit): Unit =
    check()
    if !isDerived then throw UnsupportedOperationException(s"drawCell needs a table created from Scala; $this was created by FLTK")
    if cellDrawer == null then tableOps.draw_cell(ptr0, TableExt.onDrawCell, null)
    cellDrawer = f
  private[fltk] final def fireDrawCell(ctx: Int, r: Int, c: Int, x: Int, y: Int, w: Int, h: Int): Unit =
    if !isDeleted then
      val f = cellDrawer
      if f != null then f(TableContext(ctx), r, c, x, y, w, h)

  private def quad(f: (Ptr[CInt], Ptr[CInt], Ptr[CInt], Ptr[CInt]) => Unit): (Int, Int, Int, Int) =
    val q = p
    Zone { val a = alloc[CInt](4); f(a, a + 1, a + 2, a + 3); (a(0), a(1), a(2), a(3)) }

object TableExt:
  // FLTK's draw_cell(context, R, C, X, Y, W, H), forwarded by cfltk with the table.
  private[fltk] val onDrawCell: CFuncPtr9[Ptr[Fl_Widget], CInt, CInt, CInt, CInt, CInt, CInt, CInt, Ptr[Byte], Unit] =
    CFuncPtr9.fromScalaFunction {
      (w: Ptr[Fl_Widget], ctx: CInt, r: CInt, c: CInt, x: CInt, y: CInt, ww: CInt, hh: CInt, _: Ptr[Byte]) =>
        Callbacks.guard(()) {
          Registry.get(w.asInstanceOf[Raw]).foreach {
            case t: TableExt => t.fireDrawCell(ctx, r, c, x, y, ww, hh)
            case _           => ()
          }
        }
    }

  extension [T <: TableExt](t: T)
    /** Draws the table: FLTK calls `f(table, context, row, col, x, y, w, h)`
      * for the page start (`StartPage`: set the font...), each visible header
      * (`RowHeader`/`ColHeader`) and cell (`Cell`), and the end (`EndPage`).
      * Draw with `fltk.Draw`, clipped to (x, y, w, h). Replaces the previous one.
      * Exceptions go to `App.onError`.
      */
    def drawCell(f: (T, TableContext, Int, Int, Int, Int, Int, Int) => Unit): Unit =
      t.setDrawCellFn((ctx, r, c, x, y, w, h) => f(t, ctx, r, c, x, y, w, h))

/** `TableRow`: a table whose selection is whole rows. The select mode is its
  * type: `withType(TableRowSelectMode.Multi.code)`.
  */
trait TableRowMethods:
  self: TableRow =>
  private def tr = raw.asInstanceOf[Ptr[Fl_Table_Row]]
  def rowSelected(row: Int): Boolean = sysTable.Fl_Table_Row_row_selected(tr, row) == 1
  /** Selects, deselects or toggles a row. False if the row doesn't exist or nothing changed. */
  def selectRow(row: Int, flag: TableRowSelectFlag = TableRowSelectFlag.Select): Boolean =
    sysTable.Fl_Table_Row_select_row(tr, row, flag.code) == 1
  def selectAllRows(flag: TableRowSelectFlag = TableRowSelectFlag.Select): Unit =
    sysTable.Fl_Table_Row_select_all_rows(tr, flag.code)
  /** Removes all rows (and columns, and child widgets): FLTK's `Fl_Table_Row::clear`. */
  def clearRows(): Unit = sysTable.Fl_Table_Row_clear_rows(tr)
  def selectMode: TableRowSelectMode = TableRowSelectMode(typeCode)
  def selectMode_=(m: TableRowSelectMode): Unit = typeCode = m.code

/** The `flag` of `Fl_Table_Row::select_row`: 0 deselect, 1 select, 2 toggle. */
opaque type TableRowSelectFlag = Int
object TableRowSelectFlag:
  inline def apply(code: Int): TableRowSelectFlag = code
  val Deselect: TableRowSelectFlag = 0
  val Select: TableRowSelectFlag   = 1
  val Toggle: TableRowSelectFlag   = 2
  extension (v: TableRowSelectFlag)
    inline def code: Int = v
    def name: String = v match
      case 0 => "Deselect"
      case 1 => "Select"
      case 2 => "Toggle"
      case _ => s"TableRowSelectFlag($v)"
