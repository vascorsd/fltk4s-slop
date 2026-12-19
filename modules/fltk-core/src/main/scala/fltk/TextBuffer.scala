package fltk

import scala.collection.mutable
import scala.scalanative.runtime.{fromRawPtr, Intrinsics}
import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.sys.{text as t, Fl_Text_Buffer}

final class TextBufferClosedException(what: String) extends IllegalStateException(s"$what was already closed")

/** FLTK's `Fl_Text_Buffer` (Rust's `TextBuffer`): the text shown and edited
  * by TextDisplay/TextEditor. Positions are byte offsets into the UTF-8 text.
  *
  * Ownership (as in FLTK and Rust): a display does NOT own its buffer, but
  * uses it until it is deleted or given another one. So:
  *  - `TextBuffer()` creates a buffer you own: `close()` it when no display
  *    uses it any more. Closing one still attached to a live display throws
  *    instead of leaving the display with freed memory. A buffer you never
  *    close lives as long as the program, which is what Rust's examples do.
  *  - buffers a widget made itself (SimpleTerminal's, `display.buffer` when
  *    we didn't set it) are borrowed: `close()` does nothing, and they die
  *    with their widget.
  *
  * Modify/predelete callbacks live in a registry (the C side holds an id)
  * and are freed by their `Registration.remove()` or by `close()`.
  * GUI thread only.
  */
final class TextBuffer private (ptr0: Ptr[Fl_Text_Buffer], val owned: Boolean) extends AutoCloseable:
  App.checkThread()
  private var closed = false
  // displays this buffer was attached to (as text or style buffer)
  private[fltk] val users = mutable.Set.empty[DisplayExt]
  private val regs        = mutable.Set.empty[TextBuffer.Registration]

  def isClosed: Boolean = closed
  private[fltk] def markGone(): Unit =
    if !closed then
      closed = true
      regs.toList.foreach(_.forget())
      TextBuffer.live.remove(ptr0.toLong)
  private def check(): Unit =
    App.checkThread()
    if closed then throw TextBufferClosedException(toString)
  /** The C pointer (for `fltk.sys`). */
  def raw: Ptr[Fl_Text_Buffer] = { check(); ptr0 }
  private def p = raw

  /** The same open buffer. A closed buffer equals only itself, not a new buffer
    * at the same address (regress/handle_address_reuse).
    */
  override def equals(o: Any): Boolean = o match
    case b: TextBuffer => (b eq this) || (b.ptr0Long == ptr0Long && !closed && !b.closed)
    case _             => false
  private[fltk] def ptr0Long: Long = ptr0.toLong
  override def hashCode: Int = ptr0Long.hashCode
  override def toString: String = s"TextBuffer@${java.lang.Long.toHexString(ptr0Long)}" + (if closed then " (closed)" else "")

  /** Displays currently showing this buffer (as text or style buffer). */
  def attachedTo: List[DisplayExt] =
    App.checkThread()
    users.filterInPlace(d => !d.isDeleted && d.usesBuffer(ptr0))
    users.toList

  /** Frees the buffer (if you own it) and its callbacks. Idempotent. Throws
    * if a live display still uses it: give that display another buffer (or
    * `setBuffer(None)`) first.
    */
  def close(): Unit =
    App.checkThread()
    if !closed && owned then
      val inUse = attachedTo
      if inUse.nonEmpty then throw IllegalStateException(s"$this is still used by ${inUse.mkString(", ")}")
      regs.toList.foreach(_.remove())
      markGone()
      t.Fl_Text_Buffer_delete(ptr0)

  // --- text --------------------------------------------------------------------
  /** The whole text (a copy). */
  def text: String = NativeStrings.takeMalloced(t.Fl_Text_Buffer_text(p)).getOrElse("")
  /** Replaces the whole text. */
  def text_=(s: String): Unit = { val q = p; Zone(t.Fl_Text_Buffer_set_text(q, toCString(s))) }
  def setText(s: String): Unit = text = s
  def append(s: String): Unit = { val q = p; Zone(t.Fl_Text_Buffer_append(q, toCString(s))) }
  /** Appends raw bytes (may contain NULs). */
  def appendBytes(b: Array[Byte]): Unit =
    val q = p
    Zone {
      val c = alloc[CChar](math.max(1, b.length))
      var i = 0
      while i < b.length do { c(i) = b(i); i += 1 }
      t.Fl_Text_Buffer_append2(q, c, b.length)
    }
  /** Length in bytes. */
  def length: Int = t.Fl_Text_Buffer_length(p)
  def isEmpty: Boolean = length == 0
  /** Removes bytes [start, end). */
  def remove(start: Int, end: Int): Unit = t.Fl_Text_Buffer_remove(p, start, end)
  /** Text of bytes [start, end). */
  def textRange(start: Int, end: Int): Option[String] = NativeStrings.takeMalloced(t.Fl_Text_Buffer_text_range(p, start, end))
  def insert(pos: Int, s: String): Unit = { val q = p; Zone(t.Fl_Text_Buffer_insert(q, pos, toCString(s))) }
  /** Replaces bytes [start, end) with `s`. */
  def replace(start: Int, end: Int, s: String): Unit = { val q = p; Zone(t.Fl_Text_Buffer_replace(q, start, end, toCString(s))) }
  /** Copies bytes [start, end) of `source` to position `to`. */
  def copyFrom(source: TextBuffer, start: Int, end: Int, to: Int): Unit =
    // FLTK 1.4.5 copies within one buffer with memcpy on overlapping memory
    // (fixed on master, bfd24d0b; FINDINGS 6.6): go through a temporary.
    if source eq this then
      val tmp = TextBuffer()
      try
        tmp.copyFrom(this, start, end, 0)
        t.Fl_Text_Buffer_copy(p, tmp.raw, 0, tmp.length, to)
      finally tmp.close()
    else t.Fl_Text_Buffer_copy(p, source.raw, start, end, to)
  /** A new buffer (owned by you) with the same text. */
  def copy(): TextBuffer = { val b = TextBuffer(); b.copyFrom(this, 0, length, 0); b }

  // --- undo --------------------------------------------------------------------
  /** Undoes the last change; false if there was nothing to undo. */
  def undo(): Boolean = t.Fl_Text_Buffer_undo(p, null) != 0
  /** Redoes the last undo; the cursor position after it, None if nothing to redo. */
  def redo(): Option[Int] =
    val q = p
    Zone { val cp = alloc[CInt](1); if t.Fl_Text_Buffer_redo(q, cp) != 0 then Some(cp(0)) else None }
  /** Enables/disables undo (Rust's `can_undo(flag)`). */
  def canUndo_=(on: Boolean): Unit = setCanUndo(on)
  def setCanUndo(on: Boolean): Unit = t.Fl_Text_Buffer_canUndo(p, (if on then 1 else 0).toByte)
  /** True if undo is enabled and there is something to undo. */
  def canUndo: Boolean = t.Fl_Text_Buffer_can_undo(p) != 0
  def canRedo: Boolean = t.Fl_Text_Buffer_can_redo(p) != 0

  // --- files -------------------------------------------------------------------
  private def io(what: String, path: String)(f: CString => Int): Unit =
    val q = p
    val r = Zone(f(toCString(path)))
    if r != 0 then throw java.io.IOException(s"$what '$path' failed (error $r)")
  /** Replaces the text with the file's. Throws IOException on failure. */
  def loadFile(path: String): Unit =
    if !java.io.File(path).exists then throw java.io.FileNotFoundException(path)
    io("loading", path)(c => t.Fl_Text_Buffer_load_file(ptr0, c))
  /** Writes the text to the file. Throws IOException on failure. */
  def saveFile(path: String): Unit = io("saving", path)(c => t.Fl_Text_Buffer_save_file(ptr0, c))
  /** Inserts the file's text at `pos`. */
  def insertFile(path: String, pos: Int, bufLen: Int = 128 * 1024): Unit =
    if !java.io.File(path).exists then throw java.io.FileNotFoundException(path)
    io("inserting", path)(c => t.Fl_Text_Buffer_insertfile(ptr0, c, pos, bufLen))
  def appendFile(path: String, bufLen: Int = 128 * 1024): Unit =
    if !java.io.File(path).exists then throw java.io.FileNotFoundException(path)
    io("appending", path)(c => t.Fl_Text_Buffer_appendfile(ptr0, c, bufLen))
  /** Writes bytes [start, end) to the file. */
  def outputFile(path: String, start: Int, end: Int, bufLen: Int = 128 * 1024): Unit =
    io("writing", path)(c => t.Fl_Text_Buffer_outputfile(ptr0, c, start, end, bufLen))

  // --- selections ----------------------------------------------------------------
  def tabDistance: Int = t.Fl_Text_Buffer_tab_distance(p)
  def tabDistance_=(n: Int): Unit = t.Fl_Text_Buffer_set_tab_distance(p, n)
  private def range(f: (Ptr[CInt], Ptr[CInt]) => CInt): Option[(Int, Int)] =
    Zone { val a = alloc[CInt](2); if f(a, a + 1) != 0 then Some((a(0), a(1))) else None }

  def select(start: Int, end: Int): Unit = t.Fl_Text_Buffer_select(p, start, end)
  def selected: Boolean = t.Fl_Text_Buffer_selected(p) != 0
  def unselect(): Unit = t.Fl_Text_Buffer_unselect(p)
  /** (start, end) of the selection, None if nothing is selected. */
  def selectionPosition: Option[(Int, Int)] = { val q = p; range(t.Fl_Text_Buffer_selection_position(q, _, _)) }
  def selectionText: String = NativeStrings.takeMalloced(t.Fl_Text_Buffer_selection_text(p)).getOrElse("")
  def removeSelection(): Unit = t.Fl_Text_Buffer_remove_selection(p)
  def replaceSelection(s: String): Unit = { val q = p; Zone(t.Fl_Text_Buffer_replace_selection(q, toCString(s))) }
  def secondarySelect(start: Int, end: Int): Unit = t.Fl_Text_Buffer_secondary_select(p, start, end)
  def secondarySelected: Boolean = t.Fl_Text_Buffer_secondary_selected(p) != 0
  def secondaryUnselect(): Unit = t.Fl_Text_Buffer_secondary_unselect(p)
  def secondarySelectionPosition: Option[(Int, Int)] = { val q = p; range(t.Fl_Text_Buffer_secondary_selection_position(q, _, _)) }
  def secondarySelectionText: String = NativeStrings.takeMalloced(t.Fl_Text_Buffer_secondary_selection_text(p)).getOrElse("")
  def removeSecondarySelection(): Unit = t.Fl_Text_Buffer_remove_secondary_selection(p)
  def replaceSecondarySelection(s: String): Unit = { val q = p; Zone(t.Fl_Text_Buffer_replace_secondary_selection(q, toCString(s))) }
  def highlight(start: Int, end: Int): Unit = t.Fl_Text_Buffer_highlight(p, start, end)
  def isHighlighted: Boolean = t.Fl_Text_Buffer_is_highlighted(p) != 0
  def unhighlight(): Unit = t.Fl_Text_Buffer_unhighlight(p)
  def highlightPosition: Option[(Int, Int)] = { val q = p; range(t.Fl_Text_Buffer_highlight_position(q, _, _)) }
  def highlightText: String = NativeStrings.takeMalloced(t.Fl_Text_Buffer_highlight_text(p)).getOrElse("")

  // --- lines, words, chars ----------------------------------------------------------
  /** The line containing `pos`, without its newline. */
  def lineText(pos: Int): String = NativeStrings.takeMalloced(t.Fl_Text_Buffer_line_text(p, pos)).getOrElse("")
  def lineStart(pos: Int): Int = t.Fl_Text_Buffer_line_start(p, pos)
  def lineEnd(pos: Int): Int = t.Fl_Text_Buffer_line_end(p, pos)
  def wordStart(pos: Int): Int = t.Fl_Text_Buffer_word_start(p, pos)
  def wordEnd(pos: Int): Int = t.Fl_Text_Buffer_word_end(p, pos)
  /** Newlines between start and end. */
  def countLines(start: Int, end: Int): Int = t.Fl_Text_Buffer_count_lines(p, start, end)
  /** The Unicode code point at byte `pos`, None past the end. */
  def charAt(pos: Int): Option[Int] =
    val q = p
    if pos < 0 || pos >= t.Fl_Text_Buffer_length(q) then None else Some(t.Fl_Text_Buffer_char_at(q, pos).toInt)
  def byteAt(pos: Int): Byte = t.Fl_Text_Buffer_byte_at(p, pos).toByte
  /** `pos` moved back to the start of its UTF-8 character. */
  def utf8Align(pos: Int): Int = t.Fl_Text_Buffer_utf8_align(p, pos)
  def isWordSeparator(pos: Int): Boolean = t.Fl_Text_Buffer_is_word_separator(p, pos) != 0

  // --- search ------------------------------------------------------------------
  /** Position of `s` at or after `start`. */
  def searchForward(start: Int, s: String, matchCase: Boolean = true): Option[Int] =
    val q = p
    Zone { val f = alloc[CInt](1); if t.Fl_Text_Buffer_search_forward(q, start, toCString(s), f, if matchCase then 1 else 0) != 0 then Some(f(0)) else None }
  /** Start of the last match of `s` that begins at or before `start`. */
  def searchBackward(start: Int, s: String, matchCase: Boolean = true): Option[Int] =
    val q = p
    Zone { val f = alloc[CInt](1); if t.Fl_Text_Buffer_search_backward(q, start, toCString(s), f, if matchCase then 1 else 0) != 0 then Some(f(0)) else None }
  def findCharForward(start: Int, codePoint: Int): Option[Int] =
    val q = p
    Zone { val f = alloc[CInt](1); if t.Fl_Text_Buffer_findchar_forward(q, start, codePoint.toUInt, f) != 0 then Some(f(0)) else None }
  def findCharBackward(start: Int, codePoint: Int): Option[Int] =
    val q = p
    Zone { val f = alloc[CInt](1); if t.Fl_Text_Buffer_findchar_backward(q, start, codePoint.toUInt, f) != 0 then Some(f(0)) else None }

  // --- callbacks -----------------------------------------------------------------
  /** Runs `f(pos, inserted, deleted, restyled, deletedText)` after every
    * change. `deletedText` is "" when FLTK doesn't provide it. Also runs when
    * the selection changes (inserted = deleted = 0, FINDINGS 6.5): test
    * `inserted != 0 || deleted != 0` to react to edits only. Returns a
    * handle to remove it.
    */
  def addModifyCallback(f: (Int, Int, Int, Int, String) => Unit): TextBuffer.Registration =
    val q   = p
    val reg = TextBuffer.Registration(this, isPredelete = false)
    TextBuffer.modify(reg.id) = f
    regs += reg
    t.Fl_Text_Buffer_add_modify_callback(q, TextBuffer.modifyTrampoline, reg.data)
    reg
  /** Runs `f(pos, deleted)` before text is deleted. */
  def addPredeleteCallback(f: (Int, Int) => Unit): TextBuffer.Registration =
    val q   = p
    val reg = TextBuffer.Registration(this, isPredelete = true)
    TextBuffer.predelete(reg.id) = f
    regs += reg
    t.Fl_Text_Buffer_add_predelete_callback(q, TextBuffer.predeleteTrampoline, reg.data)
    reg
  /** Calls all modify callbacks (with the whole text as "inserted"). */
  def callModifyCallbacks(): Unit = t.Fl_Text_Buffer_call_modify_callbacks(p)
  def callPredeleteCallbacks(): Unit = t.Fl_Text_Buffer_call_predelete_callbacks(p)

  private[fltk] def unregister(r: TextBuffer.Registration): Unit =
    regs -= r
    if !closed then
      if r.isPredelete then t.Fl_Text_Buffer_remove_predelete_callback(ptr0, TextBuffer.predeleteTrampoline, r.data)
      else t.Fl_Text_Buffer_remove_modify_callback(ptr0, TextBuffer.modifyTrampoline, r.data)
  private[fltk] def dropReg(r: TextBuffer.Registration): Unit = regs -= r

object TextBuffer:
  // Every live wrapper, by C pointer: `display.buffer` returns the same object.
  private[fltk] val live = mutable.LongMap.empty[TextBuffer]

  /** A new, empty buffer that you own (see the class comment). */
  def apply(): TextBuffer =
    App.checkThread()
    val q = t.Fl_Text_Buffer_new()
    if q == null then throw OutOfMemoryError("Fl_Text_Buffer_new")
    val b = new TextBuffer(q, owned = true)
    live(q.toLong) = b
    b

  /** A new buffer with `text`. */
  def apply(text: String): TextBuffer = { val b = apply(); b.text = text; b }

  /** The wrapper for a buffer pointer: ours if we know it, else borrowed. */
  private[fltk] def wrap(q: Ptr[Fl_Text_Buffer]): Option[TextBuffer] =
    if q == null then None
    else
      live.get(q.toLong).filter(!_.isClosed).orElse {
        val b = new TextBuffer(q, owned = false)
        live(q.toLong) = b
        Some(b)
      }

  /** Takes ownership of a pointer from `fltk.sys` (freed by `close()`). */
  def unsafeFromRaw(q: Ptr[Fl_Text_Buffer]): TextBuffer =
    App.checkThread()
    val b = new TextBuffer(q, owned = true)
    live(q.toLong) = b
    b

  /** Callback handles from [[TextBuffer.addModifyCallback]] and co. */
  final class Registration private[fltk] (buf: TextBuffer, private[fltk] val isPredelete: Boolean):
    private[fltk] val id: Long = { val i = Tag | (nextId << 1); nextId += 1; i }
    private[fltk] def data: Ptr[Byte] = fromRawPtr[Byte](Intrinsics.castLongToRawPtr(id))
    private var active = true
    def isActive: Boolean = active
    /** Unregisters the callback. Idempotent. */
    def remove(): Unit =
      App.checkThread()
      if active then
        buf.unregister(this)
        forget()
    private[fltk] def forget(): Unit =
      active = false
      buf.dropReg(this)
      TextBuffer.modify.remove(id); TextBuffer.predelete.remove(id)

  private final val Tag = 0x7b00000000000001L
  private var nextId    = 1L
  private[fltk] val modify    = mutable.LongMap.empty[(Int, Int, Int, Int, String) => Unit]
  private[fltk] val predelete = mutable.LongMap.empty[(Int, Int) => Unit]

  /** Registered buffer callbacks (for leak checks). */
  def liveCallbacks: Int = { App.checkThread(); modify.size + predelete.size }

  private[fltk] val modifyTrampoline: CFuncPtr6[CInt, CInt, CInt, CInt, CString, Ptr[Byte], Unit] =
    CFuncPtr6.fromScalaFunction { (pos: CInt, ins: CInt, del: CInt, restyled: CInt, deleted: CString, d: Ptr[Byte]) =>
      Callbacks.guard(()) {
        TextBuffer.modify.get(d.toLong).foreach { f =>
          val s = if deleted == null || del <= 0 then "" else NativeStrings.fromBytes(deleted, del)
          f(pos, ins, del, restyled, s)
        }
      }
    }

  private[fltk] val predeleteTrampoline: CFuncPtr3[CInt, CInt, Ptr[Byte], Unit] =
    CFuncPtr3.fromScalaFunction { (pos: CInt, del: CInt, d: Ptr[Byte]) =>
      Callbacks.guard(())(TextBuffer.predelete.get(d.toLong).foreach(_(pos, del)))
    }
