package fltk

import scala.collection.mutable
import scala.scalanative.libc.stdlib
import scala.scalanative.runtime.{fromRawPtr, Intrinsics}
import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.ops.BrowserOps
import fltk.sys.{browser as sysBrowser, Fl_Check_Browser, Fl_File_Browser}

/** Line lists (Rust's `BrowserExt`): Browser, HoldBrowser, SelectBrowser,
  * MultiBrowser, FileBrowser. (CheckBrowser has its own API, below.)
  *
  * Lines are numbered from 1, like FLTK and Rust: line 1 is the first one,
  * `size` the last, and 0 means "none" (e.g. `value` with nothing selected).
  * Out-of-range lines are ignored (setters) or give `None`/`false` (getters):
  * several FLTK calls would crash on them (`hide(0)`, `text(0)` is NULL).
  *
  * Lines can carry formatting: `@b` bold, `@i` italic, `@c` centered, `@C<n>`
  * color... (see `formatChar`), and columns split at `columnChar` (tab by
  * default) with `columnWidths`.
  */
trait BrowserExt extends Widget:
  private[fltk] def browserOps: BrowserOps

  // Per-line data lives here, keyed by an id; the line's C `data` pointer
  // only holds the id. Ids are per browser, so they are never ambiguous.
  private val lineData           = mutable.LongMap.empty[Any]
  private var nextDataId         = 1L
  private var columnWidthsArr: Ptr[CInt] = null // FLTK keeps the pointer: we own it
  private var freeHooked         = false

  private def isFileBrowser = this.isInstanceOf[FileBrowser]

  // When the keyboard moves the selection, FLTK calls back from inside
  // `select` and then scrolls to the line it selected (`display(item)` in
  // Fl_Browser_::select_only), so a line freed by the callback is used after
  // free. `remove`, `clear`, `load` and `setText` (a longer text reallocates
  // the line) can free lines: refused from this browser's own callback.
  private def notFromOwnCallback(what: String): Unit =
    if Callbacks.runningFor.contains(ptr0.toLong) then
      throw IllegalStateException(
        s"can't $what a browser's lines from its own callback (FLTK still uses the selected line): " +
          "do it after the callback, e.g. App.execute(() => ...)")
  private def inRange(line: Int) = line >= 1 && line <= size

  // --- lines -------------------------------------------------------------------
  /** Number of lines. */
  final def size: Int = browserOps.size(p)
  /** Adds a line at the end. */
  final def add(item: String): Unit = { val q = p; Zone(browserOps.add(q, toCString(item))) }
  /** Adds a line carrying `data` (see [[data]]). */
  final def addWithData(item: String, data: Any): Unit = { add(item); setData(size, data) }
  /** Inserts a line before `line` (beyond the end: appends). */
  final def insert(line: Int, item: String): Unit = { val q = p; Zone(browserOps.insert(q, line, toCString(item))) }
  final def insertWithData(line: Int, item: String, data: Any): Unit =
    val at = if line <= 1 then 1 else math.min(line, size + 1)
    insert(line, item)
    setData(at, data)
  /** Moves line `from` to before line `to`. */
  final def moveItem(to: Int, from: Int): Unit = if inRange(from) then browserOps.move(p, to, from)
  final def swap(a: Int, b: Int): Unit = if inRange(a) && inRange(b) then browserOps.swap(p, a, b)
  /** Removes a line (and its icon and data). */
  final def remove(line: Int): Unit =
    notFromOwnCallback("remove")
    if inRange(line) then
      dropData(line)
      browserOps.remove(p, line)
  /** Removes all lines (and their icons and data). */
  final def clear(): Unit =
    notFromOwnCallback("clear")
    browserOps.clear(p)
    lineData.clear()

  /** The line's text (with its format codes), None for a line that doesn't exist. */
  final def text(line: Int): Option[String] =
    if !inRange(line) then None
    else Option(browserOps.text(p, line)).map(fromCString(_))
  final def setText(line: Int, txt: String): Unit =
    notFromOwnCallback("change")
    if inRange(line) then { val q = p; Zone(browserOps.set_text(q, line, toCString(txt))) }

  /** Replaces the lines with a text file's (for a FileBrowser: with the
    * entries of a directory, see `filter`). Throws FileNotFoundException if
    * the path doesn't exist.
    */
  final def load(path: String): Unit =
    notFromOwnCallback("load")
    val q = p
    if !java.io.File(path).exists() then throw java.io.FileNotFoundException(path)
    lineData.clear()
    Zone(browserOps.load_file(q, toCString(path)))

  // --- selection ---------------------------------------------------------------
  /** The selected line, or 0. For a MultiBrowser: the line last selected or
    * deselected (FLTK's `selection_`), not necessarily a selected one; use
    * [[selectedItems]].
    */
  final def value: Int = browserOps.value(p)
  /** Selects a line (Select/Hold/Multi browsers). False if it didn't change. */
  final def select(line: Int): Boolean = inRange(line) && browserOps.select(p, line) != 0
  final def deselect(line: Int): Boolean = inRange(line) && browserOps.select_ext(p, line, 0) != 0
  final def selected(line: Int): Boolean = inRange(line) && browserOps.selected(p, line) != 0
  /** All selected lines. */
  final def selectedItems: IndexedSeq[Int] = (1 to size).filter(selected)
  final def selectedText: Option[String] = text(value)

  // --- per-line data -----------------------------------------------------------
  /** Attaches any value to a line; it follows the line when lines move and
    * is dropped when the line is removed or the browser cleared.
    * Not for FileBrowser: FLTK keeps each entry's file icon there.
    */
  final def setData(line: Int, value: Any): Unit =
    noFileBrowserData()
    if inRange(line) then
      dropData(line)
      val id = nextDataId
      nextDataId += 1
      lineData(id) = value
      browserOps.set_data(p, line, BrowserExt.idPtr(id))
  final def data(line: Int): Option[Any] =
    noFileBrowserData()
    if !inRange(line) then None
    else lineData.get(BrowserExt.idOf(browserOps.data(p, line)))
  /** The data of `line`, if it has data of type `A`. */
  final def dataAs[A](line: Int)(using ct: scala.reflect.ClassTag[A]): Option[A] =
    data(line).collect { case a: A => a }
  /** Lines with data attached (for leak checks). */
  final def dataCount: Int = lineData.size

  private def noFileBrowserData(): Unit =
    if isFileBrowser then throw UnsupportedOperationException("FileBrowser keeps its file icons in the line data")
  private def dropData(line: Int): Unit =
    if !isFileBrowser then
      val id = BrowserExt.idOf(browserOps.data(p, line))
      if id != 0 then lineData.remove(id)

  // --- icons -------------------------------------------------------------------
  /** Sets the icon drawn at the start of a line; FLTK keeps a copy, so `img`
    * can be closed afterwards. None removes it.
    */
  final def setIcon(line: Int, img: Option[Image]): Unit =
    // cfltk copies the image before FLTK checks the line: no copy for bad lines.
    if inRange(line) then browserOps.set_icon(p, line, img.fold(null)(_.raw.asInstanceOf[Ptr[Byte]]))
  /** A copy of the line's icon (yours to close). */
  final def icon(line: Int): Option[Image] =
    if !inRange(line) then None else Image.wrap(browserOps.icon(p, line), owned = true)
  final def removeIcon(line: Int): Unit = if inRange(line) then browserOps.remove_icon(p, line)

  // --- look & scrolling --------------------------------------------------------
  final def textSize: Int = browserOps.text_size(p)
  final def textSize_=(s: Int): Unit = browserOps.set_text_size(p, s)
  /** Hides a line (it keeps its number). cfltk has no `show(line)`. */
  final def hideLine(line: Int): Unit = if inRange(line) then browserOps.hide_line(p, line)
  /** True if the line is (at least partly) scrolled into view. */
  final def displayed(line: Int): Boolean = inRange(line) && browserOps.displayed(p, line) != 0
  final def makeVisible(line: Int): Unit = if inRange(line) then browserOps.make_visible(p, line)
  /** The line shown at the top. Setting it scrolls. FLTK updates the line it
    * reads back only when the browser draws (`App.flush()`), so right after
    * setting it, or any other scrolling, it still says the old one
    * (docs/FINDINGS.md 7.6); `position` is current at once.
    */
  final def topLine: Int = browserOps.is_topline(p)
  final def topLine_=(line: Int): Unit = browserOps.topline(p, line)
  final def bottomLine(line: Int): Unit = browserOps.bottomline(p, line)
  final def middleLine(line: Int): Unit = browserOps.middleline(p, line)
  /** Vertical scroll position in pixels. */
  final def position: Int = browserOps.position(p)
  final def position_=(pos: Int): Unit = browserOps.set_position(p, pos)
  final def hposition: Int = browserOps.hposition(p)
  final def hposition_=(pos: Int): Unit = browserOps.set_hposition(p, pos)
  final def hasScrollbar: BrowserScrollbar = BrowserScrollbar(browserOps.has_scrollbar(p).toInt)
  final def hasScrollbar_=(mode: BrowserScrollbar): Unit = browserOps.set_has_scrollbar(p, mode.code.toUByte)
  /** Scrollbar width; 0 = FLTK's global default. */
  final def scrollbarSize: Int = browserOps.scrollbar_size(p)
  final def scrollbarSize_=(s: Int): Unit = browserOps.set_scrollbar_size(p, s)
  /** Sorts the lines alphabetically. */
  final def sort(): Unit = browserOps.sort(p)
  final def scrollbar: Scrollbar  = BrowserExt.scrollbarOf(browserOps.scrollbar(p))
  final def hscrollbar: Scrollbar = BrowserExt.scrollbarOf(browserOps.hscrollbar(p))

  /** The character starting format codes (default '@'). */
  final def formatChar: Char = browserOps.format_char(p).toChar
  final def formatChar_=(c: Char): Unit = browserOps.set_format_char(p, BrowserExt.ascii(c))
  /** The column separator (default tab). */
  final def columnChar: Char = browserOps.column_char(p).toChar
  final def columnChar_=(c: Char): Unit = browserOps.set_column_char(p, BrowserExt.ascii(c))
  /** Column widths in pixels (the last column takes the rest). */
  final def columnWidths: IndexedSeq[Int] =
    val a = browserOps.column_widths(p)
    if a == null then IndexedSeq.empty else Iterator.from(0).map(a(_)).takeWhile(_ != 0).toIndexedSeq
  /** FLTK keeps the array: we copy it and own the copy. 0 isn't allowed (it
    * ends the array); a negative width hides a column.
    */
  final def columnWidths_=(widths: Seq[Int]): Unit =
    require(!widths.contains(0), "column widths can't be 0 (FLTK's end marker); use -1 to hide a column")
    val q   = p
    val arr = stdlib.malloc(sizeof[CInt] * (widths.size + 1).toUSize).asInstanceOf[Ptr[CInt]]
    widths.zipWithIndex.foreach((w, i) => arr(i) = w)
    arr(widths.size) = 0
    browserOps.set_column_widths(q, arr)
    if columnWidthsArr != null then stdlib.free(columnWidthsArr.asInstanceOf[Ptr[Byte]])
    else if !freeHooked then
      freeHooked = true
      onDelete { () =>
        if columnWidthsArr != null then { stdlib.free(columnWidthsArr.asInstanceOf[Ptr[Byte]]); columnWidthsArr = null }
      }
    columnWidthsArr = arr
    redraw()

private[fltk] object BrowserExt:
  def idPtr(id: Long): Ptr[Byte] = fromRawPtr[Byte](Intrinsics.castLongToRawPtr(id))
  def idOf(p: Ptr[Byte]): Long   = if p == null then 0L else p.toLong
  def ascii(c: Char): CChar =
    require(c > 0 && c < 128, s"must be an ASCII character: '$c'")
    c.toByte
  def scrollbarOf(r: Ptr[Byte]): Scrollbar =
    Widget.fromRaw(r).collect { case s: Scrollbar => s }.getOrElse(throw IllegalStateException("no scrollbar"))

/** `FileBrowser`: lists a directory (`load(dir)`), with file-type icons. */
trait FileBrowserMethods:
  self: FileBrowser =>
  private var filterStr: CString = null // FLTK keeps the pointer: we own it

  private def fb = raw.asInstanceOf[Ptr[Fl_File_Browser]]
  /** Icon size in pixels (0 = from the text size). */
  def iconSize: Int = sysBrowser.Fl_File_Browser_iconsize(fb).toInt
  def iconSize_=(s: Int): Unit = sysBrowser.Fl_File_Browser_set_iconsize(fb, s.toUInt)
  /** File name pattern(s) shown by `load`, e.g. "*.{png,jpg}" (default "*"). */
  def filter: Option[String] = Option(sysBrowser.Fl_File_Browser_filter(fb)).map(fromCString(_))
  def filter_=(pattern: String): Unit =
    val q     = fb
    val bytes = pattern.getBytes(java.nio.charset.StandardCharsets.UTF_8)
    val c     = stdlib.malloc((bytes.length + 1).toUSize)
    bytes.indices.foreach(i => c(i) = bytes(i))
    c(bytes.length) = 0.toByte
    sysBrowser.Fl_File_Browser_set_filter(q, c)
    if filterStr != null then stdlib.free(filterStr)
    else onDelete(() => if filterStr != null then { stdlib.free(filterStr); filterStr = null })
    filterStr = c
  /** Files (default) or directories only. */
  def fileType: FileType = FileType(sysBrowser.Fl_File_Browser_filetype(fb))
  def fileType_=(t: FileType): Unit = sysBrowser.Fl_File_Browser_set_filetype(fb, t.code)

/** `CheckBrowser`: lines with check boxes (Rust's `CheckBrowser`). Items are
  * numbered from 1; out-of-range items are ignored.
  */
trait CheckBrowserMethods:
  self: CheckBrowser =>
  private def cb = raw.asInstanceOf[Ptr[Fl_Check_Browser]]
  private def inRange(i: Int) = i >= 1 && i <= nitems

  /** Adds an item; returns the number of items. */
  def add(s: String, checked: Boolean = false): Int =
    val q = cb
    Zone(sysBrowser.Fl_Check_Browser_add(q, toCString(s), if checked then 1 else 0))
  /** Removes an item; returns the number of items left. */
  def remove(item: Int): Int = if inRange(item) then sysBrowser.Fl_Check_Browser_remove(cb, item) else nitems
  def clear(): Unit = sysBrowser.Fl_Check_Browser_clear(cb)
  def nitems: Int = sysBrowser.Fl_Check_Browser_nitems(cb)
  def size: Int = nitems
  /** Number of checked items. */
  def nchecked: Int = sysBrowser.Fl_Check_Browser_nchecked(cb)
  def checked(item: Int): Boolean = inRange(item) && sysBrowser.Fl_Check_Browser_checked(cb, item) != 0
  /** Checks an item (cfltk has no call to uncheck a single item; see `checkNone`). */
  def setChecked(item: Int): Unit = if inRange(item) then sysBrowser.Fl_Check_Browser_set_checked(cb, item)
  def checkAll(): Unit  = sysBrowser.Fl_Check_Browser_check_all(cb)
  def checkNone(): Unit = sysBrowser.Fl_Check_Browser_check_none(cb)
  /** The selected (highlighted) item, or 0. */
  def value: Int = sysBrowser.Fl_Check_Browser_value(cb)
  def text(item: Int): Option[String] =
    if !inRange(item) then None else Option(sysBrowser.Fl_Check_Browser_text(cb, item)).map(fromCString(_))
  def textFont: Font = Font(sysBrowser.Fl_Check_Browser_text_font(cb))
  def textFont_=(f: Font): Unit = sysBrowser.Fl_Check_Browser_set_text_font(cb, f.code)
  def textSize: Int = sysBrowser.Fl_Check_Browser_text_size(cb)
  def textSize_=(s: Int): Unit = sysBrowser.Fl_Check_Browser_set_text_size(cb, s)
  def textColor: Color = Color(sysBrowser.Fl_Check_Browser_text_color(cb).toInt)
  def textColor_=(c: Color): Unit = sysBrowser.Fl_Check_Browser_set_text_color(cb, c.code.toUInt)
  def position: Int = sysBrowser.Fl_Check_Browser_position(cb)
  def position_=(pos: Int): Unit = sysBrowser.Fl_Check_Browser_set_position(cb, pos)
  def hposition: Int = sysBrowser.Fl_Check_Browser_hposition(cb)
  def hposition_=(pos: Int): Unit = sysBrowser.Fl_Check_Browser_set_hposition(cb, pos)
  def hasScrollbar: BrowserScrollbar = BrowserScrollbar(sysBrowser.Fl_Check_Browser_has_scrollbar(cb).toInt)
  def hasScrollbar_=(mode: BrowserScrollbar): Unit = sysBrowser.Fl_Check_Browser_set_has_scrollbar(cb, mode.code.toUByte)
  def scrollbarSize: Int = sysBrowser.Fl_Check_Browser_scrollbar_size(cb)
  def scrollbarSize_=(s: Int): Unit = sysBrowser.Fl_Check_Browser_set_scrollbar_size(cb, s)
  def sort(): Unit = sysBrowser.Fl_Check_Browser_sort(cb)
  def scrollbar: Scrollbar  = BrowserExt.scrollbarOf(sysBrowser.Fl_Check_Browser_scrollbar(cb))
  def hscrollbar: Scrollbar = BrowserExt.scrollbarOf(sysBrowser.Fl_Check_Browser_hscrollbar(cb))
