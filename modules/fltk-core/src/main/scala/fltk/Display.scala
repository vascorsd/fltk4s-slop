package fltk

import scala.collection.mutable
import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.ops.DisplayOps
import fltk.sys.{fl, text as t, Fl_Simple_Terminal, Fl_Text_Buffer, Fl_Text_Display, Fl_Text_Editor}

/** Text views (Rust's `DisplayExt`): TextDisplay, TextEditor, SimpleTerminal.
  *
  * A display shows a [[TextBuffer]] it does not own (see TextBuffer for the
  * rules). TextDisplay and TextEditor start without one: `setBuffer` first,
  * most calls throw otherwise. Positions are byte offsets in the buffer.
  */
trait DisplayExt extends Widget:
  private[fltk] def displayOps: DisplayOps

  // --- buffers -----------------------------------------------------------------
  private def getBuffer(q: fltk.ops.Raw): Ptr[Fl_Text_Buffer] = this match
    case _: TextEditor     => t.Fl_Text_Editor_get_buffer(q.asInstanceOf[Ptr[Fl_Text_Editor]])
    case _: SimpleTerminal => t.Fl_Simple_Terminal_get_buffer(q.asInstanceOf[Ptr[Fl_Simple_Terminal]])
    case _                 => t.Fl_Text_Display_get_buffer(q.asInstanceOf[Ptr[Fl_Text_Display]])
  private def getStyleBuffer(q: fltk.ops.Raw): Ptr[Fl_Text_Buffer] = this match
    case _: TextEditor     => t.Fl_Text_Editor_get_style_buffer(q.asInstanceOf[Ptr[Fl_Text_Editor]])
    case _: SimpleTerminal => t.Fl_Simple_Terminal_get_style_buffer(q.asInstanceOf[Ptr[Fl_Simple_Terminal]])
    case _                 => t.Fl_Text_Display_get_style_buffer(q.asInstanceOf[Ptr[Fl_Text_Display]])
  private def setBufferRaw(q: fltk.ops.Raw, b: Ptr[Fl_Text_Buffer]): Unit = this match
    case _: TextEditor     => t.Fl_Text_Editor_set_buffer(q.asInstanceOf[Ptr[Fl_Text_Editor]], b)
    case _: SimpleTerminal => t.Fl_Simple_Terminal_set_buffer(q.asInstanceOf[Ptr[Fl_Simple_Terminal]], b)
    case _                 => t.Fl_Text_Display_set_buffer(q.asInstanceOf[Ptr[Fl_Text_Display]], b)

  private[fltk] def usesBuffer(b: Ptr[Fl_Text_Buffer]): Boolean =
    !isDeleted && (getBuffer(ptr0) == b || getStyleBuffer(ptr0) == b)

  private var borrowedHooked = false
  /** Wraps a buffer pointer; buffers we didn't create die with this widget. */
  private def wrapBuffer(b: Ptr[Fl_Text_Buffer]): Option[TextBuffer] =
    val w = TextBuffer.wrap(b)
    w.foreach { buf =>
      buf.users += this
      if !buf.owned && !borrowedHooked then
        borrowedHooked = true
        val self = this
        onDelete(() => TextBuffer.live.values.filter(x => !x.owned && x.users.contains(self)).toList.foreach(_.markGone()))
    }
    w

  /** The buffer shown, if any. */
  final def buffer: Option[TextBuffer] = { val q = p; wrapBuffer(getBuffer(q)) }
  final def hasBuffer: Boolean = getBuffer(p) != null
  /** Shows `b` (None: no buffer). The display doesn't own it: keep it open
    * while it's shown.
    */
  final def setBuffer(b: Option[TextBuffer]): Unit =
    val q = p
    b match
      case Some(buf) => setBufferRaw(q, buf.raw); buf.users += this
      case None      => setBufferRaw(q, null)
  final def setBuffer(b: TextBuffer): Unit = setBuffer(Some(b))
  final def buffer_=(b: Option[TextBuffer]): Unit = setBuffer(b)
  /** The style buffer set by [[setHighlightData]], if any. */
  final def styleBuffer: Option[TextBuffer] = { val q = p; wrapBuffer(getStyleBuffer(q)) }

  /** `p`, after checking there is a buffer (FLTK would crash otherwise). */
  private def pb: fltk.ops.Raw =
    val q = p
    if getBuffer(q) == null then throw IllegalStateException(s"$this has no buffer: call setBuffer first")
    q

  // --- highlighting ----------------------------------------------------------------
  private var lastStyle: (Long, Seq[StyleTableEntry]) | Null = null

  /** Styles the text: byte i of `styleBuffer` ('A' + n) selects
    * `entries(n)` for byte i of the text. The display doesn't own the style
    * buffer: keep it open while used. (cfltk allocates a new style table per
    * call and never frees the old one, so calling it again with the same
    * buffer and entries is skipped.)
    */
  final def setHighlightData(styleBuffer: TextBuffer, entries: Seq[StyleTableEntry]): Unit =
    val q  = p
    val sb = styleBuffer.raw
    val es = if entries.isEmpty then Seq(StyleTableEntry(Color.Black, Font.Helvetica, 14)) else entries
    require(es.size < 127, "at most 126 styles")
    val key = (sb.toLong, es)
    val last = lastStyle
    if last == null || last != key || getStyleBuffer(q) != sb then
      Zone {
        val n      = es.size
        val colors = alloc[CUnsignedInt](n)
        val fonts  = alloc[CInt](n)
        val sizes  = alloc[CInt](n)
        val attrs  = alloc[CUnsignedInt](n)
        val bgs    = alloc[CUnsignedInt](n)
        es.zipWithIndex.foreach { (e, i) =>
          colors(i) = e.color.code.toUInt; fonts(i) = e.font.code; sizes(i) = e.size
          attrs(i) = e.attr.code.toUInt; bgs(i) = e.bgColor.code.toUInt
        }
        displayOps.set_highlight_data(q, sb.asInstanceOf[Ptr[Byte]], colors, fonts, sizes, attrs, bgs, n)
      }
      lastStyle = key
      styleBuffer.users += this
    redraw()

  /** Turns styling off: FLTK's `highlight_data(NULL, ...)`, through cfltk's
    * setter with no style buffer and no styles (FLTK's
    * src/Fl_Text_Display.cxx `highlight_data` stores the null buffer). The
    * old style buffer is no longer used and may be closed.
    */
  final def unsetHighlightData(): Unit =
    val q = p
    displayOps.set_highlight_data(q, null, null, null, null, null, null, 0)
    lastStyle = null
    redraw()

  // --- text looks ------------------------------------------------------------------
  final def textFont: Font              = Font(displayOps.text_font(p))
  final def textFont_=(f: Font): Unit   = displayOps.set_text_font(p, f.code)
  final def textSize: Int               = displayOps.text_size(p)
  final def textSize_=(s: Int): Unit    = displayOps.set_text_size(p, s)
  final def textColor: Color            = Color(displayOps.text_color(p).toInt)
  final def textColor_=(c: Color): Unit = displayOps.set_text_color(p, c.code.toUInt)

  // --- cursor & insertion --------------------------------------------------------------
  /** Scrolls so that line `topLine` (1-based) is at the top, `hOffset` px right. */
  final def scroll(topLine: Int, hOffset: Int): Unit = displayOps.scroll(pb, topLine, hOffset)
  /** Inserts at the cursor. */
  final def insert(text: String): Unit = { val q = pb; Zone(displayOps.insert(q, toCString(text))) }
  /** Types over the text at the cursor. */
  final def overstrike(text: String): Unit = { val q = pb; Zone(displayOps.overstrike(q, toCString(text))) }
  final def insertPosition: Int = displayOps.insert_position(pb)
  final def insertPosition_=(pos: Int): Unit = displayOps.set_insert_position(pb, pos)
  final def setInsertPosition(pos: Int): Unit = insertPosition = pos
  /** Scrolls so that the cursor is visible. */
  final def showInsertPosition(): Unit = displayOps.show_insert_position(pb)
  final def showCursor(on: Boolean): Unit = displayOps.show_cursor(p, if on then 1 else 0)
  final def cursorStyle: TextCursor = TextCursor(displayOps.cursor_style(p))
  final def cursorStyle_=(s: TextCursor): Unit = displayOps.set_cursor_style(p, s.code)
  final def cursorColor: Color = Color(displayOps.cursor_color(p).toInt)
  final def cursorColor_=(c: Color): Unit = displayOps.set_cursor_color(p, c.code.toUInt)
  /** Moves the cursor; false if it couldn't. */
  final def moveRight(): Boolean = displayOps.move_right(pb) != 0
  final def moveLeft(): Boolean  = displayOps.move_left(pb) != 0
  final def moveUp(): Boolean    = displayOps.move_up(pb) != 0
  final def moveDown(): Boolean  = displayOps.move_down(pb) != 0
  final def nextWord(): Unit     = displayOps.next_word(pb)
  final def previousWord(): Unit = displayOps.previous_word(pb)

  // --- positions -------------------------------------------------------------------------
  /** Window coordinates of position `pos`; None if it isn't visible. */
  final def positionToXy(pos: Int): Option[(Int, Int)] =
    val q = pb
    Zone { val a = alloc[CInt](2); if displayOps.position_to_xy(q, pos, a, a + 1) != 0 then Some((a(0), a(1))) else None }
  /** Buffer position at window coordinates (x, y). */
  final def xyToPosition(x: Int, y: Int, kind: PositionType = PositionType.Cursor): Int =
    displayOps.xy_to_position(pb, x, y, kind.code)
  /** (row, column) at window coordinates (x, y). */
  final def xyToRowCol(x: Int, y: Int, kind: PositionType = PositionType.Cursor): (Int, Int) =
    val q = pb
    Zone { val a = alloc[CInt](2); displayOps.xy_to_rowcol(q, x, y, a, a + 1, kind.code); (a(0), a(1)) }
  /** Lines between start and end (as displayed, so wrapping counts). */
  final def countLines(start: Int, end: Int, startIsLineStart: Boolean): Int =
    displayOps.count_lines(pb, start, end, if startIsLineStart then 1 else 0)
  final def lineStart(pos: Int): Int = displayOps.line_start(pb, pos)
  final def lineEnd(pos: Int, startIsLineStart: Boolean): Int = displayOps.line_end(pb, pos, if startIsLineStart then 1 else 0)
  final def skipLines(pos: Int, lines: Int, startIsLineStart: Boolean): Int =
    displayOps.skip_lines(pb, pos, lines, if startIsLineStart then 1 else 0)
  final def rewindLines(pos: Int, lines: Int): Int = displayOps.rewind_lines(pb, pos, lines)
  final def wordStart(pos: Int): Int = displayOps.word_start(pb, pos)
  final def wordEnd(pos: Int): Int = displayOps.word_end(pb, pos)
  final def xToCol(x: Double): Double = displayOps.x_to_col(p, x)
  final def colToX(col: Double): Double = displayOps.col_to_x(p, col)
  /** True if window coordinates (x, y) are in the selection. */
  final def inSelection(x: Int, y: Int): Boolean = displayOps.in_selection(pb, x, y) != 0
  final def positionStyle(lineStartPos: Int, lineLen: Int, lineIndex: Int): Int =
    displayOps.position_style(pb, lineStartPos, lineLen, lineIndex)
  /** Redraws bytes [start, end). */
  final def redisplayRange(start: Int, end: Int): Unit = displayOps.redisplay_range(pb, start, end)
  /** First visible line (1-based) and first visible column. */
  final def scrollRow: Int = displayOps.scroll_row(p)
  final def scrollCol: Int = displayOps.scroll_col(p)
  final def maintainAbsoluteTopLineNumber(on: Boolean): Unit = displayOps.maintain_absolute_top_line_number(p, if on then 1 else 0)
  final def absoluteTopLineNumber: Int = displayOps.get_absolute_top_line_number(p)
  final def absoluteTopLineNumber(oldFirstChar: Int): Unit = displayOps.absolute_top_line_number(p, oldFirstChar)
  final def maintainingAbsoluteTopLineNumber: Boolean = displayOps.maintaining_absolute_top_line_number(p) != 0
  final def resetAbsoluteTopLineNumber(): Unit = displayOps.reset_absolute_top_line_number(p)

  // --- wrapping, scrollbars, line numbers -------------------------------------------------------
  /** Line wrapping: at a column (`margin` chars), a pixel width, or the widget's width. */
  final def wrapMode(mode: WrapMode, margin: Int = 0): Unit = displayOps.wrap_mode(p, mode.code, margin)
  final def wrappedColumn(row: Int, column: Int): Int = displayOps.wrapped_column(pb, row, column)
  final def wrappedRow(row: Int): Int = displayOps.wrapped_row(pb, row)
  final def scrollbarSize: Int = displayOps.scrollbar_size(p)
  final def scrollbarSize_=(px: Int): Unit = displayOps.set_scrollbar_size(p, px)
  final def scrollbarAlign: Align = Align(displayOps.scrollbar_align(p))
  final def scrollbarAlign_=(a: Align): Unit = displayOps.set_scrollbar_align(p, a.code)
  /** Width of the line-number column (0 hides it). */
  final def linenumberWidth: Int = displayOps.linenumber_width(p)
  final def linenumberWidth_=(px: Int): Unit = displayOps.set_linenumber_width(p, px)
  final def linenumberFont: Font = Font(displayOps.linenumber_font(p))
  final def linenumberFont_=(f: Font): Unit = displayOps.set_linenumber_font(p, f.code)
  final def linenumberSize: Int = displayOps.linenumber_size(p)
  final def linenumberSize_=(s: Int): Unit = displayOps.set_linenumber_size(p, s)
  final def linenumberFgColor: Color = Color(displayOps.linenumber_fgcolor(p).toInt)
  final def linenumberFgColor_=(c: Color): Unit = displayOps.set_linenumber_fgcolor(p, c.code.toUInt)
  final def linenumberBgColor: Color = Color(displayOps.linenumber_bgcolor(p).toInt)
  final def linenumberBgColor_=(c: Color): Unit = displayOps.set_linenumber_bgcolor(p, c.code.toUInt)
  final def linenumberAlign: Align = Align(displayOps.linenumber_align(p))
  final def linenumberAlign_=(a: Align): Unit = displayOps.set_linenumber_align(p, a.code)
  /** printf format of line numbers, e.g. "%d" (FLTK copies it). */
  final def linenumberFormat: Option[String] = NativeStrings.borrowed(displayOps.linenumber_format(p))
  final def linenumberFormat_=(fmt: String): Unit = { val q = p; Zone(displayOps.set_linenumber_format(q, toCString(fmt))) }
  final def grammarUnderlineColor: Color = Color(displayOps.grammar_underline_color(p).toInt)
  final def grammarUnderlineColor_=(c: Color): Unit = displayOps.set_grammar_underline_color(p, c.code.toUInt)
  final def spellingUnderlineColor: Color = Color(displayOps.spelling_underline_color(p).toInt)
  final def spellingUnderlineColor_=(c: Color): Unit = displayOps.set_spelling_underline_color(p, c.code.toUInt)
  final def secondarySelectionColor: Color = Color(displayOps.secondary_selection_color(p).toInt)
  final def secondarySelectionColor_=(c: Color): Unit = displayOps.set_secondary_selection_color(p, c.code.toUInt)

/** One style of [[DisplayExt.setHighlightData]] (Rust's `StyleTableEntry`
  * and `StyleTableEntryExt` in one).
  */
final case class StyleTableEntry(
    color: Color,
    font: Font,
    size: Int,
    attr: TextAttr = TextAttr.None,
    bgColor: Color = Color.Background2
)

/** Extra decoration of a style (`Fl_Text_Display::ATTR_*`). */
opaque type TextAttr = Int
object TextAttr:
  inline def apply(code: Int): TextAttr = code
  val None: TextAttr          = 0x0000
  /** Use the entry's background color. */
  val BgColor: TextAttr       = 0x0001
  /** Background color across the whole line. */
  val BgColorExt: TextAttr    = 0x0003
  val Underline: TextAttr     = 0x0004
  /** Grammar suggestion (blue dotted underline). */
  val Grammar: TextAttr       = 0x0008
  /** Spelling suggestion (red dotted underline). */
  val Spelling: TextAttr      = 0x000c
  val StrikeThrough: TextAttr = 0x0010
  extension (v: TextAttr)
    inline def code: Int = v
    inline def |(o: TextAttr): TextAttr = v | o

/** Whether a position is a cursor (between characters) or a character. */
opaque type PositionType = Int
object PositionType:
  inline def apply(code: Int): PositionType = code
  val Cursor: PositionType    = 0
  val Character: PositionType = 1
  extension (v: PositionType) inline def code: Int = v

/** Mixed into the generated `TextEditor`: editing commands (FLTK's `kf_*`
  * key functions, Rust's `TextEditor` methods) and key bindings.
  */
trait TextEditorMethods:
  self: TextEditor =>
  private def ep: Ptr[Fl_Text_Editor] =
    val q = raw
    if !hasBuffer then throw IllegalStateException(s"$this has no buffer: call setBuffer first")
    q.asInstanceOf[Ptr[Fl_Text_Editor]]
  private def ok(r: CInt): Boolean = r != 0

  /** Insert (true) or overwrite mode. */
  def insertMode: Boolean = t.Fl_Text_Editor_insert_mode(raw.asInstanceOf[Ptr[Fl_Text_Editor]]) != 0
  def insertMode_=(on: Boolean): Unit = t.Fl_Text_Editor_set_insert_mode(raw.asInstanceOf[Ptr[Fl_Text_Editor]], if on then 1 else 0)
  /** Whether Tab moves the focus (true) or is typed. */
  def tabNav: Boolean = t.Fl_Text_Editor_tab_nav(raw.asInstanceOf[Ptr[Fl_Text_Editor]]) != 0
  def tabNav_=(on: Boolean): Unit = t.Fl_Text_Editor_set_tab_nav(raw.asInstanceOf[Ptr[Fl_Text_Editor]], if on then 1 else 0)

  /** Copies the selection to the clipboard. */
  def copy(): Boolean = ok(t.Fl_Text_Editor_kf_copy(ep))
  def cut(): Boolean = ok(t.Fl_Text_Editor_kf_cut(ep))
  /** Pastes the clipboard (asynchronously: FLTK delivers it as an event). */
  def paste(): Boolean = ok(t.Fl_Text_Editor_kf_paste(ep))
  /** Undoes the last edit; false (no crash) when there's nothing to undo. */
  def undo(): Boolean = ok(t.Fl_Text_Editor_kf_undo(ep))
  def redo(): Boolean = ok(t.Fl_Text_Editor_kf_redo(ep))
  def kfDefault(c: Key): Boolean = ok(t.Fl_Text_Editor_kf_default(c.code, ep))
  def kfIgnore(c: Key): Boolean = ok(t.Fl_Text_Editor_kf_ignore(c.code, ep))
  def kfBackspace(): Boolean = ok(t.Fl_Text_Editor_kf_backspace(ep))
  def kfEnter(): Boolean = ok(t.Fl_Text_Editor_kf_enter(ep))
  def kfMove(c: Key): Boolean = ok(t.Fl_Text_Editor_kf_move(c.code, ep))
  def kfShiftMove(c: Key): Boolean = ok(t.Fl_Text_Editor_kf_shift_move(c.code, ep))
  def kfCtrlMove(c: Key): Boolean = ok(t.Fl_Text_Editor_kf_ctrl_move(c.code, ep))
  def kfCtrlShiftMove(c: Key): Boolean = ok(t.Fl_Text_Editor_kf_c_s_move(c.code, ep))
  def kfMetaMove(c: Key): Boolean = ok(t.Fl_Text_Editor_kf_meta_move(c.code, ep))
  def kfMetaShiftMove(c: Key): Boolean = ok(t.Fl_Text_Editor_kf_m_s_move(c.code, ep))
  def kfHome(): Boolean = ok(t.Fl_Text_Editor_kf_home(ep))
  def kfEnd(): Boolean = ok(t.Fl_Text_Editor_kf_end(ep))
  def kfLeft(): Boolean = ok(t.Fl_Text_Editor_kf_left(ep))
  def kfUp(): Boolean = ok(t.Fl_Text_Editor_kf_up(ep))
  def kfRight(): Boolean = ok(t.Fl_Text_Editor_kf_right(ep))
  def kfDown(): Boolean = ok(t.Fl_Text_Editor_kf_down(ep))
  def kfPageUp(): Boolean = ok(t.Fl_Text_Editor_kf_page_up(ep))
  def kfPageDown(): Boolean = ok(t.Fl_Text_Editor_kf_page_down(ep))
  def kfInsert(): Boolean = ok(t.Fl_Text_Editor_kf_insert(ep))
  def kfDelete(): Boolean = ok(t.Fl_Text_Editor_kf_delete(ep))
  def kfSelectAll(): Boolean = ok(t.Fl_Text_Editor_kf_select_all(ep))

  /** Runs `f(key, editor)` when `key` is pressed with exactly the modifiers
    * `state` (or any modifiers with [[TextEditor.AnyState]]); return true if
    * handled. Overrides FLTK's binding for that key. Freed with the editor.
    */
  def addKeyBinding(key: Key, state: Shortcut)(f: (Key, TextEditor) => Boolean): Unit =
    val q = raw
    KeyBindings.add(self, key.code, state.code, f)
    t.Fl_Text_Editor_add_key_binding(q.asInstanceOf[Ptr[Fl_Text_Editor]], key.code, state.code, KeyBindings.trampoline)
  /** Removes the binding of `key` with `state` (ours or FLTK's). */
  def removeKeyBinding(key: Key, state: Shortcut): Unit =
    val q = raw
    t.Fl_Text_Editor_remove_key_binding(q.asInstanceOf[Ptr[Fl_Text_Editor]], key.code, state.code)
    KeyBindings.remove(q.toLong, key.code, state.code)

trait TextEditorStatics:
  /** Key-binding state matching any modifiers (FL_TEXT_EDITOR_ANY_STATE). */
  val AnyState: Shortcut = Shortcut(-1)

/** Scala key bindings of text editors: FLTK's key functions get no user
  * data, only (key, editor), so one trampoline looks the closure up by
  * (editor, key, modifier state) the way FLTK matches bindings.
  */
private[fltk] object KeyBindings:
  private[fltk] val byKey = mutable.HashMap.empty[(Long, Int), List[(Int, (Key, TextEditor) => Boolean)]]
  private val hooked = mutable.Set.empty[Long]
  def count: Int = byKey.valuesIterator.map(_.size).sum

  def add(ed: TextEditor, key: Int, state: Int, f: (Key, TextEditor) => Boolean): Unit =
    val e = ed.ptr0.toLong
    byKey((e, key)) = (state, f) :: byKey.getOrElse((e, key), Nil).filterNot(_._1 == state)
    if hooked.add(e) then ed.onDelete { () =>
      hooked -= e
      byKey.keys.filter(_._1 == e).toList.foreach(byKey.remove)
    }
  def remove(e: Long, key: Int, state: Int): Unit =
    byKey.get((e, key)).foreach { l =>
      val rest = l.filterNot(_._1 == state)
      if rest.isEmpty then byKey.remove((e, key)) else byKey((e, key)) = rest
    }

  private final val Mods = 0x10000 | 0x40000 | 0x80000 | 0x400000 // FL_SHIFT|FL_CTRL|FL_ALT|FL_META

  val trampoline: CFuncPtr2[CInt, Ptr[Fl_Text_Editor], CInt] =
    CFuncPtr2.fromScalaFunction { (key: CInt, e: Ptr[Fl_Text_Editor]) =>
      Callbacks.guard(0) {
        val state = fl.Fl_event_state() & Mods
        val hit = KeyBindings.byKey.get((e.toLong, key)).flatMap(_.find((s, _) => s == -1 || s == state))
        (hit, Widget.fromRaw(e.asInstanceOf[fltk.ops.Raw])) match
          case (Some((_, f)), Some(ed: TextEditor)) => if f(Key(key), ed) then 1 else 0
          case _                                    => 0
      }
    }

/** Mixed into the generated `SimpleTerminal`: a TextDisplay for logs, with
  * its own buffer and ANSI color support. (Rust deprecates it for Terminal.)
  */
trait SimpleTerminalMethods:
  self: SimpleTerminal =>
  private def sp: Ptr[Fl_Simple_Terminal] = raw.asInstanceOf[Ptr[Fl_Simple_Terminal]]
  /** Scroll to the end on append. */
  def stayAtBottom: Boolean = t.Fl_Simple_Terminal_stay_at_bottom(sp) != 0
  def stayAtBottom_=(on: Boolean): Unit = t.Fl_Simple_Terminal_set_stay_at_bottom(sp, if on then 1 else 0)
  /** Max lines kept (older ones are dropped). */
  def historyLines: Int = t.Fl_Simple_Terminal_history_lines(sp)
  def historyLines_=(n: Int): Unit = t.Fl_Simple_Terminal_set_history_lines(sp, n)
  /** Interpret ANSI color escapes. */
  def ansi: Boolean = t.Fl_Simple_Terminal_ansi(sp) != 0
  def ansi_=(on: Boolean): Unit = t.Fl_Simple_Terminal_set_ansi(sp, if on then 1 else 0)
  def append(s: String): Unit = { val q = sp; Zone(t.Fl_Simple_Terminal_append(q, toCString(s))) }
  def appendBytes(b: Array[Byte]): Unit =
    val q = sp
    Zone {
      val c = alloc[CChar](math.max(1, b.length)); var i = 0
      while i < b.length do { c(i) = b(i); i += 1 }
      t.Fl_Simple_Terminal_append2(q, c, b.length)
    }
  /** All the text (history included). */
  def text: String = NativeStrings.takeMalloced(t.Fl_Simple_Terminal_text(sp)).getOrElse("") // malloc'd by Fl_Text_Buffer::text
  def text_=(s: String): Unit = { val q = sp; Zone(t.Fl_Simple_Terminal_set_text(q, toCString(s))) }
  def clear(): Unit = t.Fl_Simple_Terminal_clear(sp)
  def removeLines(start: Int, count: Int): Unit = t.Fl_Simple_Terminal_remove_lines(sp, start, count)
