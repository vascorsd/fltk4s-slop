package fltk

import java.nio.charset.StandardCharsets.UTF_8
import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.sys.{term as t, Fl_Terminal, Fl_Terminal_Utf8Char}

/** Mixed into the generated `Terminal` (FLTK 1.4's `Fl_Terminal`, Rust's
  * `terminal::Terminal`): a terminal-like text widget with ANSI/xterm escape
  * sequences, colors, attributes, a cursor, a scrollback history.
  *
  * Rows/columns are display coordinates (0-based). `clear()` (from the group
  * API) clears the screen into the history, as `Fl_Terminal::clear` does.
  * `Fl_Terminal_printf` is variadic and not bound: format in Scala and
  * `append`.
  */
trait TerminalMethods:
  self: Terminal =>
  private def tp: Ptr[Fl_Terminal] = raw.asInstanceOf[Ptr[Fl_Terminal]]
  private def b(on: Boolean): CInt = if on then 1 else 0
  private def withBytes[A](s: Array[Byte])(f: (CString, Int) => A): A =
    Zone {
      val c = alloc[CChar](s.length + 1); var i = 0
      while i < s.length do { c(i) = s(i); i += 1 }
      c(s.length) = 0.toByte
      f(c, s.length)
    }

  // --- output --------------------------------------------------------------------
  /** Interprets ANSI escape sequences (default on). */
  def ansi: Boolean = t.Fl_Terminal_ansi(tp) != 0
  def ansi_=(on: Boolean): Unit = t.Fl_Terminal_set_ansi(tp, b(on))
  /** Appends UTF-8 text at the cursor (escape sequences handled if `ansi`). */
  def append(s: String): Unit = { val q = tp; Zone(t.Fl_Terminal_append(q, toCString(s))) }
  /** Appends raw bytes (UTF-8, possibly split mid-character). */
  def appendU8(s: Array[Byte]): Unit = { val q = tp; withBytes(s)((c, n) => t.Fl_Terminal_append_u8(q, c, n)) }
  /** Appends ASCII only (other bytes are dropped or shown as unknown). */
  def appendAscii(s: String): Unit = { val q = tp; Zone(t.Fl_Terminal_append_ascii(q, toCString(s))) }
  def appendUtf8(s: String): Unit = { val q = tp; Zone(t.Fl_Terminal_append_utf8(q, toCString(s))) }
  def appendUtf8U8(s: Array[Byte]): Unit = { val q = tp; withBytes(s)((c, n) => t.Fl_Terminal_append_utf8_u8(q, c, n)) }
  /** Prints an ASCII char at the cursor and advances it (no redraw). */
  def printChar(c: Char): Unit = t.Fl_Terminal_print_char(tp, c.toByte)
  /** Prints one character (any Unicode) at the cursor (no redraw). */
  def printCharUtf8(c: Int): Unit =
    val q = tp
    withBytes(String(Character.toChars(c)).getBytes(UTF_8))((s, n) => t.Fl_Terminal_print_char_utf8(q, s, n))
  /** Puts a printable ASCII char at display (row, col); no range checks in FLTK, so checked here. */
  def plotChar(c: Char, row: Int, col: Int): Unit =
    val q = tp; checkCell(row, col); t.Fl_Terminal_plot_char(q, c.toByte, row, col)
  def plotCharUtf8(c: Int, row: Int, col: Int): Unit =
    val q = tp; checkCell(row, col)
    withBytes(String(Character.toChars(c)).getBytes(UTF_8))((s, n) => t.Fl_Terminal_plot_char_utf8(q, s, n, row, col))
  private def checkCell(row: Int, col: Int): Unit =
    require(row >= 0 && row < displayRows && col >= 0 && col < displayColumns, s"cell ($row, $col) outside the display")
  /** Translation of CR/LF on output (default LF_TO_CRLF). */
  def outputTranslate: OutFlags = OutFlags(t.Fl_Terminal_output_translate(tp).toInt)
  def outputTranslate_=(f: OutFlags): Unit = t.Fl_Terminal_set_output_translate(tp, f.code.toUInt)
  /** Show unknown/invalid characters as '¿'. */
  def showUnknown: Boolean = t.Fl_Terminal_show_unknown(tp) != 0
  def showUnknown_=(on: Boolean): Unit = t.Fl_Terminal_set_show_unknown(tp, b(on))

  /** All the text, scrollback history included: up to the cursor's line,
    * or to the bottom of the screen if `linesBelowCursor`.
    */
  def text(linesBelowCursor: Boolean = false): String =
    NativeStrings.takeMalloced(t.Fl_Terminal_text(tp, b(linesBelowCursor))).getOrElse("")
  def selectionText: String = NativeStrings.takeMalloced(t.Fl_Terminal_selection_text(tp)).getOrElse("")
  def selectionTextLen: Int = t.Fl_Terminal_selection_text_len(tp)
  /** (srow, scol, erow, ecol) of the mouse selection, if any. */
  def selection: Option[(Int, Int, Int, Int)] =
    val q = tp
    Zone { val a = alloc[CInt](4); if t.Fl_Terminal_get_selection(q, a) != 0 then Some((a(0), a(1), a(2), a(3))) else None }
  def isSelection: Boolean = t.Fl_Terminal_is_selection(tp) != 0
  def isInsideSelection(row: Int, col: Int): Boolean = t.Fl_Terminal_is_inside_selection(tp, row, col) != 0
  def clearMouseSelection(): Unit = t.Fl_Terminal_clear_mouse_selection(tp)

  // --- clearing ------------------------------------------------------------------
  /** Clears the screen to `c` and homes the cursor. */
  def clearToColor(c: Color): Unit = t.Fl_Terminal_clear_to_color(tp, c.code.toUInt)
  /** Clears the screen (into the history if `scrollToHist`); the cursor stays. */
  def clearScreen(scrollToHist: Boolean): Unit = t.Fl_Terminal_clear_screen(tp, b(scrollToHist))
  def clearScreenHome(scrollToHist: Boolean): Unit = t.Fl_Terminal_clear_screen_home(tp, b(scrollToHist))
  def clearHistory(): Unit = t.Fl_Terminal_clear_history(tp)
  /** Clears to the end of the display / line, the current line, display row `row`, to the start of display / line. */
  def clearEod(): Unit = t.Fl_Terminal_clear_eod(tp)
  def clearEol(): Unit = t.Fl_Terminal_clear_eol(tp)
  def clearCurLine(): Unit = t.Fl_Terminal_clear_cur_line(tp)
  def clearLine(row: Int): Unit = t.Fl_Terminal_clear_line(tp, row)
  def clearSod(): Unit = t.Fl_Terminal_clear_sod(tp)
  def clearSol(): Unit = t.Fl_Terminal_clear_sol(tp)
  /** Default colors, clears screen/history/selection, homes the cursor. */
  def resetTerminal(): Unit = t.Fl_Terminal_reset_terminal(tp)

  // --- editing -------------------------------------------------------------------
  def insertChar(c: Char, rep: Int): Unit = t.Fl_Terminal_insert_char(tp, c.toByte, rep)
  def insertCharEol(c: Char, row: Int, col: Int, rep: Int): Unit = t.Fl_Terminal_insert_char_eol(tp, c.toByte, row, col, rep)
  def insertRows(count: Int): Unit = t.Fl_Terminal_insert_rows(tp, count)
  def deleteChars(row: Int, col: Int, count: Int): Unit = t.Fl_Terminal_delete_chars(tp, row, col, count)
  def deleteCurChars(count: Int): Unit = t.Fl_Terminal_delete_cur_chars(tp, count)
  def deleteRows(count: Int): Unit = t.Fl_Terminal_delete_rows(tp, count)

  // --- cursor --------------------------------------------------------------------
  def cursorRow: Int = t.Fl_Terminal_cursor_row(tp)
  def cursorRow_=(r: Int): Unit = t.Fl_Terminal_set_cursor_row(tp, r)
  def cursorCol: Int = t.Fl_Terminal_cursor_col(tp)
  def cursorCol_=(c: Int): Unit = t.Fl_Terminal_set_cursor_col(tp, c)
  def cursorHome(): Unit = t.Fl_Terminal_cursor_home(tp)
  def cursorUp(count: Int, doScroll: Boolean = false): Unit = t.Fl_Terminal_cursor_up(tp, count, b(doScroll))
  def cursorDown(count: Int, doScroll: Boolean = false): Unit = t.Fl_Terminal_cursor_down(tp, count, b(doScroll))
  def cursorLeft(count: Int): Unit = t.Fl_Terminal_cursor_left(tp, count)
  def cursorRight(count: Int, doScroll: Boolean = false): Unit = t.Fl_Terminal_cursor_right(tp, count, b(doScroll))
  /** Scrolls the display up `count` rows (into the history). */
  def scroll(count: Int): Unit = t.Fl_Terminal_scroll(tp, count)
  def cursorBgColor: Color = Color(t.Fl_Terminal_cursor_bg_color(tp).toInt)
  def cursorBgColor_=(c: Color): Unit = t.Fl_Terminal_set_cursor_bg_color(tp, c.code.toUInt)
  def cursorFgColor: Color = Color(t.Fl_Terminal_cursor_fg_color(tp).toInt)
  def cursorFgColor_=(c: Color): Unit = t.Fl_Terminal_set_cursor_fg_color(tp, c.code.toUInt)

  // --- geometry ------------------------------------------------------------------
  def displayRows: Int = t.Fl_Terminal_display_rows(tp)
  def displayColumns: Int = t.Fl_Terminal_display_columns(tp)
  def displayColumns_=(n: Int): Unit = t.Fl_Terminal_set_display_columns(tp, n)
  def historyRows: Int = t.Fl_Terminal_history_rows(tp)
  def historyRows_=(n: Int): Unit = t.Fl_Terminal_set_history_rows(tp, n)
  /** History rows in use. */
  def historyUse: Int = t.Fl_Terminal_history_use(tp)
  def marginBottom: Int = t.Fl_Terminal_margin_bottom(tp)
  def marginBottom_=(n: Int): Unit = t.Fl_Terminal_set_margin_bottom(tp, n)
  def marginLeft: Int = t.Fl_Terminal_margin_left(tp)
  def marginLeft_=(n: Int): Unit = t.Fl_Terminal_set_margin_left(tp, n)
  def marginRight: Int = t.Fl_Terminal_margin_right(tp)
  def marginRight_=(n: Int): Unit = t.Fl_Terminal_set_margin_right(tp, n)
  def marginTop: Int = t.Fl_Terminal_margin_top(tp)
  def marginTop_=(n: Int): Unit = t.Fl_Terminal_set_margin_top(tp, n)
  /** Rows / columns that fit in `px` pixels with the current font. */
  def hToRow(px: Int): Int = t.Fl_Terminal_h_to_row(tp, px)
  def wToCol(px: Int): Int = t.Fl_Terminal_w_to_col(tp, px)

  // --- redraw & scrollbars ---------------------------------------------------------
  /** Max redraw rate in seconds (for RedrawStyle.RateLimited). */
  def redrawRate: Float = t.Fl_Terminal_redraw_rate(tp)
  def redrawRate_=(s: Float): Unit = t.Fl_Terminal_set_redraw_rate(tp, s)
  def redrawStyle: RedrawStyle = RedrawStyle(t.Fl_Terminal_redraw_style(tp))
  def redrawStyle_=(s: RedrawStyle): Unit = t.Fl_Terminal_set_redraw_style(tp, s.code)
  /** Scrollbar trough size: this widget's, or FLTK's global one when 0. */
  def scrollbarActualSize: Int = t.Fl_Terminal_scrollbar_actual_size(tp)
  def scrollbarSize: Int = t.Fl_Terminal_scrollbar_size(tp)
  def scrollbarSize_=(n: Int): Unit = t.Fl_Terminal_set_scrollbar_size(tp, n)
  def hscrollbarStyle: ScrollbarStyle = ScrollbarStyle(t.Fl_Terminal_hscrollbar_style(tp))
  def hscrollbarStyle_=(s: ScrollbarStyle): Unit = t.Fl_Terminal_set_hscrollbar_style(tp, s.code)
  /** The vertical / horizontal scrollbars (children FLTK made). */
  def scrollbar: Scrollbar = scrollbarOf(t.Fl_Terminal_scrollbar(tp).asInstanceOf[Ptr[Byte]])
  def hscrollbar: Scrollbar = scrollbarOf(t.Fl_Terminal_hscrollbar(tp).asInstanceOf[Ptr[Byte]])
  private def scrollbarOf(r: Ptr[Byte]): Scrollbar = Widget.fromRaw(r) match
    case Some(s: Scrollbar) => s
    case _                  => Scrollbar.unsafeFromRaw(r.asInstanceOf[fltk.ops.Raw])

  // --- colors & attributes ---------------------------------------------------------
  def selectionFgColor: Color = Color(t.Fl_Terminal_selection_fg_color(tp).toInt)
  def selectionFgColor_=(c: Color): Unit = t.Fl_Terminal_set_selection_fg_color(tp, c.code.toUInt)
  def selectionBgColor: Color = Color(t.Fl_Terminal_selection_bg_color(tp).toInt)
  def selectionBgColor_=(c: Color): Unit = t.Fl_Terminal_set_selection_bg_color(tp, c.code.toUInt)
  /** Attributes of text appended from now on. */
  def textAttrib: Attrib = Attrib(t.Fl_Terminal_text_attrib(tp).toInt)
  def textAttrib_=(a: Attrib): Unit = t.Fl_Terminal_set_text_attrib(tp, a.code.toUByte)
  def textFgColor: Color = Color(t.Fl_Terminal_text_fg_color(tp).toInt)
  def textFgColor_=(c: Color): Unit = t.Fl_Terminal_set_text_fg_color(tp, c.code.toUInt)
  def textBgColor: Color = Color(t.Fl_Terminal_text_bg_color(tp).toInt)
  def textBgColor_=(c: Color): Unit = t.Fl_Terminal_set_text_bg_color(tp, c.code.toUInt)
  /** Sets fg and the default fg. */
  def setTextColor(c: Color): Unit = t.Fl_Terminal_set_text_color(tp, c.code.toUInt)
  def textFgColorDefault: Color = Color(t.Fl_Terminal_text_fg_color_default(tp).toInt)
  def textFgColorDefault_=(c: Color): Unit = t.Fl_Terminal_set_text_fg_color_default(tp, c.code.toUInt)
  def textBgColorDefault: Color = Color(t.Fl_Terminal_text_bg_color_default(tp).toInt)
  def textBgColorDefault_=(c: Color): Unit = t.Fl_Terminal_set_text_bg_color_default(tp, c.code.toUInt)
  def setTextFgColorXterm(c: XtermColor): Unit = t.Fl_Terminal_set_text_fg_color_xterm(tp, c.code.toUByte)
  def setTextBgColorXterm(c: XtermColor): Unit = t.Fl_Terminal_set_text_bg_color_xterm(tp, c.code.toUByte)
  def textFont: Font = Font(t.Fl_Terminal_text_font(tp))
  def textFont_=(f: Font): Unit = t.Fl_Terminal_set_text_font(tp, f.code)
  def textSize: Int = t.Fl_Terminal_text_size(tp)
  def textSize_=(n: Int): Unit = t.Fl_Terminal_set_text_size(tp, n)

  // --- ring buffer (low level) ---------------------------------------------------------
  def dispSrow: Int = t.Fl_Terminal_disp_srow(tp)
  def dispErow: Int = t.Fl_Terminal_disp_erow(tp)
  def histSrow: Int = t.Fl_Terminal_hist_srow(tp)
  def histErow: Int = t.Fl_Terminal_hist_erow(tp)
  def histUse: Int = t.Fl_Terminal_hist_use(tp)
  def histUseSrow: Int = t.Fl_Terminal_hist_use_srow(tp)
  def offset: Int = t.Fl_Terminal_offset(tp)
  def ringSrow: Int = t.Fl_Terminal_ring_srow(tp)
  def ringErow: Int = t.Fl_Terminal_ring_erow(tp)
  def ringRows: Int = t.Fl_Terminal_ring_rows(tp)
  /** The character cell under the cursor (a view: valid until the terminal changes). */
  def u8cCursor: Utf8Char = Utf8Char(t.Fl_Terminal_u8c_cursor(tp))
  /** Display row `row` (views, valid until the terminal changes). */
  def u8cDispRow(row: Int): BuffRow =
    require(row >= 0 && row < displayRows, s"display row $row out of range"); row0(t.Fl_Terminal_u8c_disp_row(tp, row))
  def u8cHistRow(row: Int): BuffRow =
    require(row >= 0 && row < historyRows, s"history row $row out of range"); row0(t.Fl_Terminal_u8c_hist_row(tp, row))
  def u8cHistUseRow(row: Int): BuffRow =
    require(row >= 0 && row < historyUse, s"history row $row out of range"); row0(t.Fl_Terminal_u8c_hist_use_row(tp, row))
  def u8cRingRow(row: Int): BuffRow =
    require(row >= 0 && row < ringRows, s"ring row $row out of range"); row0(t.Fl_Terminal_u8c_ring_row(tp, row))
  private def row0(p: Ptr[Fl_Terminal_Utf8Char]): BuffRow = BuffRow(p, displayColumns, self)

/** A character cell of a Terminal (FLTK's `Fl_Terminal::Utf8Char`): a view
  * into the terminal's ring buffer, valid until the terminal changes.
  */
final class Utf8Char private[fltk] (val raw: Ptr[Fl_Terminal_Utf8Char]):
  private def p = { App.checkThread(); raw }
  /** The character's UTF-8 bytes. */
  def textUtf8: Array[Byte] =
    val q = p
    val s = t.Fl_Terminal_Utf8Char_text_utf8(q)
    Array.tabulate(t.Fl_Terminal_Utf8Char_length(q))(i => s(i).toByte)
  def text: String = String(textUtf8, UTF_8)
  def attrib: Attrib = Attrib(t.Fl_Terminal_Utf8Char_attrib(p).toInt)
  def fgColor: Color = Color(t.Fl_Terminal_Utf8Char_fgcolor(p).toInt)
  def bgColor: Color = Color(t.Fl_Terminal_Utf8Char_bgcolor(p).toInt)
  /** The displayed colors (bold/dim applied); with `term`, a transparent bg is the terminal's color. */
  def attrFgColor(term: Option[Terminal] = None): Color =
    Color(t.Fl_Terminal_Utf8Char_attr_fgcolor(p, term.fold(null)(_.raw.asInstanceOf[Ptr[Fl_Terminal]])).toInt)
  def attrBgColor(term: Option[Terminal] = None): Color =
    Color(t.Fl_Terminal_Utf8Char_attr_bgcolor(p, term.fold(null)(_.raw.asInstanceOf[Ptr[Fl_Terminal]])).toInt)
  def charFlags: CharFlags = CharFlags(t.Fl_Terminal_Utf8Char_charflags(p).toInt)
  def isChar(c: Char): Boolean = t.Fl_Terminal_Utf8Char_is_char(p, c.toByte) != 0
  def length: Int = t.Fl_Terminal_Utf8Char_length(p)
  def maxUtf8: Int = t.Fl_Terminal_Utf8Char_max_utf8(p)
  /** Width in pixels with the current font (set by the terminal while drawing). */
  def pwidth: Double = t.Fl_Terminal_Utf8Char_pwidth(p)
  def pwidthInt: Int = t.Fl_Terminal_Utf8Char_pwidth_int(p)
  override def toString: String = s"Utf8Char('$text' fg=${fgColor.code.toHexString} bg=${bgColor.code.toHexString} $attrib)"

object Utf8Char:
  /** A standalone cell with a printable ASCII char (for tests; never freed, as in Rust). */
  def apply(c: Char): Utf8Char = { App.checkThread(); new Utf8Char(t.Fl_Terminal_Utf8Char_new_obj(c.toByte.toUByte)) }
  private[fltk] def apply(p: Ptr[Fl_Terminal_Utf8Char]): Utf8Char = new Utf8Char(p)

/** A row of terminal cells (a view, valid until the terminal changes). */
final class BuffRow private[fltk] (raw: Ptr[Fl_Terminal_Utf8Char], val length: Int, term: Terminal):
  private val charSize = t.Fl_Terminal_Utf8Char_size().toInt
  private def at(i: Int) = Utf8Char((raw.asInstanceOf[Ptr[Byte]] + i.toLong * charSize).asInstanceOf[Ptr[Fl_Terminal_Utf8Char]])
  /** Cell `i`. */
  def col(i: Int): Utf8Char =
    require(i >= 0 && i < length, s"column $i out of range (length $length)")
    term.check(); at(i)
  def cells: IndexedSeq[Utf8Char] = (0 until length).map(col)
  /** This row without trailing blanks that look the same as the last one. */
  def trim: BuffRow =
    term.check()
    var n = length
    if n > 0 && at(n - 1).text == " " then
      val last = at(n - 1)
      val (a, fg, bg) = (last.attrib, last.fgColor, last.bgColor)
      n -= 1
      while n > 0 && { val c = at(n - 1); c.text == " " && c.attrib == a && c.fgColor == fg && c.bgColor == bg } do n -= 1
    BuffRow(raw, n, term)
  def text: String = cells.map(_.text).mkString

/** Text attributes of terminal cells (`Fl_Terminal::Attrib`). */
opaque type Attrib = Int
object Attrib:
  inline def apply(code: Int): Attrib = code
  val Normal: Attrib    = 0x00
  val Bold: Attrib      = 0x01
  val Dim: Attrib       = 0x02
  val Italic: Attrib    = 0x04
  val Underline: Attrib = 0x08
  val Inverse: Attrib   = 0x20
  val Strikeout: Attrib = 0x80
  extension (v: Attrib)
    inline def code: Int = v
    inline def |(o: Attrib): Attrib = v | o
    inline def has(o: Attrib): Boolean = (v & o) == o

/** Output CR/LF translation (`Fl_Terminal::OutFlags`). */
opaque type OutFlags = Int
object OutFlags:
  inline def apply(code: Int): OutFlags = code
  val Off: OutFlags      = 0x00
  val CrToLf: OutFlags   = 0x01
  val LfToCr: OutFlags   = 0x02
  val LfToCrlf: OutFlags = 0x04
  extension (v: OutFlags)
    inline def code: Int = v
    inline def |(o: OutFlags): OutFlags = v | o

/** Per-cell color flags (`Fl_Terminal::CharFlags`). */
opaque type CharFlags = Int
object CharFlags:
  inline def apply(code: Int): CharFlags = code
  val None: CharFlags    = 0x00
  val FgXterm: CharFlags = 0x01
  val BgXterm: CharFlags = 0x02
  extension (v: CharFlags)
    inline def code: Int = v
    inline def |(o: CharFlags): CharFlags = v | o

/** `Fl_Terminal::RedrawStyle`. */
opaque type RedrawStyle = Int
object RedrawStyle:
  inline def apply(code: Int): RedrawStyle = code
  val NoRedraw: RedrawStyle    = 0
  val RateLimited: RedrawStyle = 1
  val PerWrite: RedrawStyle    = 2
  extension (v: RedrawStyle) inline def code: Int = v

/** `Fl_Terminal::ScrollbarStyle`. */
opaque type ScrollbarStyle = Int
object ScrollbarStyle:
  inline def apply(code: Int): ScrollbarStyle = code
  val Off: ScrollbarStyle  = 0
  val Auto: ScrollbarStyle = 1
  val On: ScrollbarStyle   = 2
  extension (v: ScrollbarStyle) inline def code: Int = v

/** The 8 xterm colors (indexes for `setTextFgColorXterm`), and the colors
  * Fl_Terminal uses for them (Rust's `Color::Xterm*`).
  */
opaque type XtermColor = Int
object XtermColor:
  inline def apply(code: Int): XtermColor = code
  val Black: XtermColor   = 0
  val Red: XtermColor     = 1
  val Green: XtermColor   = 2
  val Yellow: XtermColor  = 3
  val Blue: XtermColor    = 4
  val Magenta: XtermColor = 5
  val Cyan: XtermColor    = 6
  val White: XtermColor   = 7
  extension (v: XtermColor) inline def code: Int = v

  // Colors as the terminal stores them (fg / bg variants).
  val FgBlack: Color   = Color(0x00000000)
  val FgRed: Color     = Color(0xd0000000)
  val FgGreen: Color   = Color(0x00d00000)
  val FgYellow: Color  = Color(0xd0d00000)
  val FgBlue: Color    = Color(0x0000d000)
  val FgMagenta: Color = Color(0xd000d000)
  val FgCyan: Color    = Color(0x00d0d000)
  val FgWhite: Color   = Color(0xd0d0d000)
  val BgRed: Color     = Color(0xc0000000)
  val BgGreen: Color   = Color(0x00c00000)
  val BgYellow: Color  = Color(0xc0c00000)
  val BgBlue: Color    = Color(0x0000c000)
  val BgMagenta: Color = Color(0xd000c000)
  val BgCyan: Color    = Color(0x00c0c000)
  val BgWhite: Color   = Color(0xc0c0c000)
  /** "See-through" background: the widget's color shows. */
  val TransparentBg: Color = Color(0xffffffff)
