package fltk

import scala.collection.mutable
import scala.scalanative.runtime.{fromRawPtr, Intrinsics}
import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.sys.{dialog as d, Fl_File_Chooser, Fl_Native_File_Chooser}

/** The platform's file dialog (FLTK's `Fl_Native_File_Chooser`, Rust's
  * `dialog::NativeFileChooser`): GTK/zenity/kdialog, Cocoa or Win32.
  * {{{
  * Using(NativeFileChooser(FileDialogType.BrowseFile)) { fc =>
  *   fc.filter = "*.{txt,md}"
  *   if fc.show() == NativeFileChooser.Result.Picked then println(fc.filename)
  * }
  * }}}
  * Not a widget: `close()` it. FLTK copies every string given to it.
  */
final class NativeFileChooser private (ptr0: Ptr[Fl_Native_File_Chooser]) extends AutoCloseable:
  private var closed = false
  private def p: Ptr[Fl_Native_File_Chooser] =
    App.checkThread()
    if closed then throw IllegalStateException("NativeFileChooser was closed")
    ptr0

  /** Shows the dialog and waits (a nested event loop). Throws
    * IllegalStateException with FLTK's message if it couldn't be shown.
    */
  def show(): NativeFileChooser.Result =
    d.Fl_Native_File_Chooser_show(p) match
      case 0  => NativeFileChooser.Result.Picked
      case 1  => NativeFileChooser.Result.Cancelled
      case _  => throw IllegalStateException(s"file dialog failed: ${errmsg.getOrElse("unknown error")}")
  /** The (first) picked path; None if nothing was picked. */
  def filename: Option[String] = NativeStrings.borrowed(d.Fl_Native_File_Chooser_filename(p))
  /** All picked paths (multi-selection types). */
  def filenames: IndexedSeq[String] =
    val q = p
    (0 until d.Fl_Native_File_Chooser_count(q)).flatMap(i => NativeStrings.borrowed(d.Fl_Native_File_Chooser_filenames(q, i)))
  def count: Int = d.Fl_Native_File_Chooser_count(p)
  /** Starting directory. */
  def directory: Option[String] = NativeStrings.borrowed(d.Fl_Native_File_Chooser_directory(p))
  def directory_=(dir: String): Unit = { val q = p; Zone(d.Fl_Native_File_Chooser_set_directory(q, toCString(dir))) }
  // cfltk has no getters for options, type, title and preset file: these
  // remember the last value set, so `fc.title = ...` works like elsewhere.
  private var options0  = FileDialogOptions(0)
  private var kind0     = FileDialogType(0)
  private var title0    = ""
  private var preset0   = ""
  def options: FileDialogOptions = options0
  def options_=(o: FileDialogOptions): Unit = { d.Fl_Native_File_Chooser_set_option(p, o.code); options0 = o }
  def setOption(o: FileDialogOptions): Unit = options_=(o)
  def kind: FileDialogType = kind0
  def kind_=(t: FileDialogType): Unit = { d.Fl_Native_File_Chooser_set_type(p, t.code); kind0 = t }
  def title: String = title0
  def title_=(s: String): Unit = { val q = p; Zone(d.Fl_Native_File_Chooser_set_title(q, toCString(s))); title0 = s }
  /** Filters, e.g. "*.txt" or "Text\t*.txt\nC files\t*.{c,h}". */
  def filter: Option[String] = NativeStrings.borrowed(d.Fl_Native_File_Chooser_filter(p))
  def filter_=(f: String): Unit = { val q = p; Zone(d.Fl_Native_File_Chooser_set_filter(q, toCString(f))) }
  def filterValue: Int = d.Fl_Native_File_Chooser_filter_value(p)
  def filterValue_=(i: Int): Unit = d.Fl_Native_File_Chooser_set_filter_value(p, i)
  /** Default file name for save dialogs. */
  def presetFile: String = preset0
  def presetFile_=(f: String): Unit = { val q = p; Zone(d.Fl_Native_File_Chooser_set_preset_file(q, toCString(f))); preset0 = f }
  def errmsg: Option[String] = NativeStrings.borrowed(d.Fl_Native_File_Chooser_errmsg(p))

  def close(): Unit =
    App.checkThread()
    if !closed then { closed = true; d.Fl_Native_File_Chooser_delete(ptr0) }

object NativeFileChooser:
  enum Result:
    case Picked, Cancelled
  def apply(kind: FileDialogType = FileDialogType.BrowseFile): NativeFileChooser =
    App.checkThread()
    new NativeFileChooser(d.Fl_Native_File_Chooser_new(kind.code))

/** FLTK's own file chooser window (`Fl_File_Chooser`, Rust's
  * `dialog::FileChooser`). `show()` returns at once; use [[showAndWait]] or
  * run the event loop until `!shown`. Values are 1-based, as in FLTK.
  * FLTK keeps some string pointers (title, labels), so the strings given
  * are copied and freed by `close()`.
  */
final class FileChooser private (ptr0: Ptr[Fl_File_Chooser], kept0: List[CString]) extends AutoCloseable:
  private var closed = false
  private var kept   = kept0
  private var cbId   = 0L
  private def p: Ptr[Fl_File_Chooser] =
    App.checkThread()
    if closed then throw IllegalStateException("FileChooser was closed")
    ptr0
  private def keep(s: String): CString = { val c = NativeStrings.strdup(s); kept ::= c; c }

  def show(): Unit = d.Fl_File_Chooser_show(p)
  def hide(): Unit = d.Fl_File_Chooser_hide(p)
  def shown: Boolean = d.Fl_File_Chooser_shown(p) != 0
  def visible: Boolean = d.Fl_File_Chooser_visible(p) != 0
  /** Shows it and runs the event loop until it's closed; returns the picked
    * path(s) (empty if cancelled).
    */
  def showAndWait(): IndexedSeq[String] =
    show()
    while !closed && shown do App.waitFor(1e20)
    if closed then IndexedSeq.empty else values
  /** Path `i` (1-based) of the selection. */
  def value(i: Int = 1): Option[String] = NativeStrings.borrowed(d.Fl_File_Chooser_value(p, i))
  def values: IndexedSeq[String] = (1 to count).flatMap(i => value(i))
  def value_=(path: String): Unit = { val q = p; Zone(d.Fl_File_Chooser_set_value(q, toCString(path))) }
  def count: Int = d.Fl_File_Chooser_count(p)
  def directory: Option[String] = NativeStrings.borrowed(d.Fl_File_Chooser_directory(p))
  def directory_=(dir: String): Unit = { val q = p; Zone(d.Fl_File_Chooser_set_directory(q, toCString(dir))) }
  def filter: Option[String] = NativeStrings.borrowed(d.Fl_File_Chooser_filter(p))
  def filter_=(f: String): Unit = { val q = p; d.Fl_File_Chooser_set_filter(q, keep(f)) }
  def filterValue: Int = d.Fl_File_Chooser_filter_value(p)
  def filterValue_=(i: Int): Unit = d.Fl_File_Chooser_set_filter_value(p, i)
  /** Window title. */
  def label: Option[String] = NativeStrings.borrowed(d.Fl_File_Chooser_label(p))
  def label_=(s: String): Unit = { val q = p; d.Fl_File_Chooser_set_label(q, keep(s)) }
  def okLabel: Option[String] = NativeStrings.borrowed(d.Fl_File_Chooser_ok_label(p))
  def okLabel_=(s: String): Unit = { val q = p; d.Fl_File_Chooser_set_ok_label(q, keep(s)) }
  def preview: Boolean = d.Fl_File_Chooser_preview(p) != 0
  def preview_=(on: Boolean): Unit = d.Fl_File_Chooser_set_preview(p, if on then 1 else 0)
  def rescan(): Unit = d.Fl_File_Chooser_rescan(p)
  def rescanKeepFilename(): Unit = d.Fl_File_Chooser_rescan_keep_filename(p)
  def kind: FileChooserType = FileChooserType(d.Fl_File_Chooser_type(p))
  def kind_=(t: FileChooserType): Unit = d.Fl_File_Chooser_set_type(p, t.code)
  def iconSize: Int = d.Fl_File_Chooser_iconsize(p).toInt
  def iconSize_=(n: Int): Unit = d.Fl_File_Chooser_set_iconsize(p, n.toUByte)
  def color: Color = Color(d.Fl_File_Chooser_color(p).toInt)
  def color_=(c: Color): Unit = d.Fl_File_Chooser_set_color(p, c.code.toUInt)
  def textColor: Color = Color(d.Fl_File_Chooser_text_color(p).toInt)
  def textColor_=(c: Color): Unit = d.Fl_File_Chooser_set_text_color(p, c.code.toUInt)
  def textFont: Font = Font(d.Fl_File_Chooser_text_font(p))
  def textFont_=(f: Font): Unit = d.Fl_File_Chooser_set_text_font(p, f.code)
  def textSize: Int = d.Fl_File_Chooser_text_size(p)
  def textSize_=(n: Int): Unit = d.Fl_File_Chooser_set_text_size(p, n)
  def setPosition(x: Int, y: Int): Unit = d.Fl_File_Chooser_set_position(p, x, y)
  def setSize(w: Int, h: Int): Unit = d.Fl_File_Chooser_set_size(p, w, h)
  def x: Int = d.Fl_File_Chooser_x(p)
  def y: Int = d.Fl_File_Chooser_y(p)
  def w: Int = d.Fl_File_Chooser_w(p)
  def h: Int = d.Fl_File_Chooser_h(p)
  /** Its "New folder", "Preview" and "Show hidden" buttons. */
  def newButton: Option[Widget] = Widget.fromRaw(d.Fl_File_Chooser_newButton(p))
  def previewButton: Option[Widget] = Widget.fromRaw(d.Fl_File_Chooser_previewButton(p))
  def showHiddenButton: Option[Widget] = Widget.fromRaw(d.Fl_File_Chooser_showHiddenButton(p))
  /** Runs `f` when the selection changes or the user picks. */
  def setCallback(f: FileChooser => Unit): Unit =
    val q = p
    FileChooser.callbacks.remove(cbId)
    cbId = FileChooser.newId()
    FileChooser.callbacks(cbId) = () => f(this)
    d.Fl_File_Chooser_set_callback(q, FileChooser.trampoline, fromRawPtr[Byte](Intrinsics.castLongToRawPtr(cbId)))

  /** Deletes the chooser (and its window). Idempotent. */
  def close(): Unit =
    App.checkThread()
    if !closed then
      closed = true
      FileChooser.callbacks.remove(cbId)
      d.Fl_File_Chooser_delete(ptr0)
      kept.foreach(NativeStrings.free); kept = Nil

object FileChooser:
  /** A chooser starting in `dir`, showing files matching `pattern`
    * ("*.{c,h}", or several separated by tabs), of `kind` (Single, Multi,
    * Create, Directory: combine with |), with window title `title`.
    */
  def apply(dir: String, pattern: String, kind: FileChooserType, title: String): FileChooser =
    App.checkThread()
    val cs = List(dir, pattern, title).map(NativeStrings.strdup)
    new FileChooser(d.Fl_File_Chooser_new(cs(0), cs(1), kind.code, cs(2)), cs)

  private[fltk] val callbacks = mutable.LongMap.empty[() => Unit]
  private var next      = 1L
  private def newId(): Long = { next += 1; 0x3a00000000000001L | (next << 1) }
  private val trampoline: CFuncPtr2[Ptr[Fl_File_Chooser], Ptr[Byte], Unit] =
    CFuncPtr2.fromScalaFunction { (_: Ptr[Fl_File_Chooser], data: Ptr[Byte]) =>
      Callbacks.guard(())(FileChooser.callbacks.get(data.toLong).foreach(_()))
    }

  // Texts of all FLTK file choosers (FLTK keeps the pointers: copied, kept forever).
  private def keepForever(s: String)(f: CString => Unit): Unit = { App.checkThread(); f(NativeStrings.strdup(s)) }
  def setAddFavoritesLabel(s: String): Unit    = keepForever(s)(d.Fl_File_Chooser_set_add_favorites_label)
  def setAllFilesLabel(s: String): Unit        = keepForever(s)(d.Fl_File_Chooser_set_all_files_label)
  def setCustomFilterLabel(s: String): Unit    = keepForever(s)(d.Fl_File_Chooser_set_custom_filter_label)
  def setExistingFileLabel(s: String): Unit    = keepForever(s)(d.Fl_File_Chooser_set_existing_file_label)
  def setFavoritesLabel(s: String): Unit       = keepForever(s)(d.Fl_File_Chooser_set_favorites_label)
  def setFilenameLabel(s: String): Unit        = keepForever(s)(d.Fl_File_Chooser_set_filename_label)
  def setFilesystemsLabel(s: String): Unit     = keepForever(s)(d.Fl_File_Chooser_set_filesystems_label)
  def setManageFavoritesLabel(s: String): Unit = keepForever(s)(d.Fl_File_Chooser_set_manage_favorites_label)
  def setNewDirectoryLabel(s: String): Unit    = keepForever(s)(d.Fl_File_Chooser_set_new_directory_label)
  def setNewDirectoryTooltip(s: String): Unit  = keepForever(s)(d.Fl_File_Chooser_set_new_directory_tooltip)
  def setPreviewLabel(s: String): Unit         = keepForever(s)(d.Fl_File_Chooser_set_preview_label)
  def setSaveLabel(s: String): Unit            = keepForever(s)(d.Fl_File_Chooser_set_save_label)
  def setShowLabel(s: String): Unit            = keepForever(s)(d.Fl_File_Chooser_set_show_label)
  def setHiddenLabel(s: String): Unit          = keepForever(s)(d.Fl_File_Chooser_set_hidden_label)

/** FLTK's one-call file dialogs (`fl_file_chooser`, `fl_dir_chooser`):
  * modal, nested event loop. None if cancelled.
  */
object FileDialogs:
  /** Picks a file matching `pattern`, starting from `fname`. */
  def fileChooser(message: String, pattern: String, fname: String = "", relative: Boolean = false): Option[String] =
    App.checkThread()
    Zone(NativeStrings.borrowed(d.Fl_file_chooser(toCString(message), toCString(pattern), toCString(fname), if relative then 1 else 0)))
  /** Picks a directory. */
  def dirChooser(message: String, fname: String = "", relative: Boolean = false): Option[String] =
    App.checkThread()
    Zone(NativeStrings.borrowed(d.Fl_dir_chooser(toCString(message), toCString(fname), if relative then 1 else 0)))
