package fltk

import scala.scalanative.libc.stdlib
import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.sys.dialog

/** Modal dialogs (FLTK's `fl_ask.H`, Rust's `fltk::dialog`). Each call runs a
  * nested event loop and returns when the user answers. Meanwhile the rest of
  * the UI keeps redrawing, timers and other callbacks keep running (they may
  * re-enter your code), and work queued with `App.execute` keeps running.
  * GUI thread only.
  *
  * The texts are shown as is: cfltk passes them through a `"%s"` format, so
  * `%` needs no escaping.
  *
  * The `(x, y, ...)` variants place the dialog at (x, y); the others center
  * it on the mouse (FLTK's "hotspot", see [[hotspot]]) or the screen.
  */
object Dialog:
  def message(text: String): Unit = { App.checkThread(); Zone(dialog.Fl_message2(toCString(text))) }
  def message(x: Int, y: Int, text: String): Unit = { App.checkThread(); Zone(dialog.Fl_message(x, y, toCString(text))) }
  def alert(text: String): Unit = { App.checkThread(); Zone(dialog.Fl_alert2(toCString(text))) }
  def alert(x: Int, y: Int, text: String): Unit = { App.checkThread(); Zone(dialog.Fl_alert(x, y, toCString(text))) }
  /** Rust's names for the default-position variants. */
  def messageDefault(text: String): Unit = message(text)
  def alertDefault(text: String): Unit   = alert(text)

  /** Up to three buttons, right to left: `button1` is the default one
    * (Enter). An empty `button2` isn't shown (an empty `button1` shows as a
    * blank button: only the third one is optional in cfltk). Returns the index
    * of the button clicked; closing the dialog (Esc, close button) counts as
    * button 0.
    */
  def choice(text: String, button0: String, button1: String, button2: String = ""): Int =
    App.checkThread()
    // cfltk calls strlen(button2): never pass NULL, "" means "no button".
    Zone(dialog.Fl_choice2(toCString(text), toCString(button0), toCString(button1), toCString(button2)))
  def choice(x: Int, y: Int, text: String, button0: String, button1: String, button2: String): Int =
    App.checkThread()
    Zone(dialog.Fl_choice(x, y, toCString(text), toCString(button0), toCString(button1), toCString(button2)))

  /** Like [[choice]], but closing the dialog gives None (Rust's `choice2`). */
  def choice2(text: String, button0: String, button1: String, button2: String = ""): Option[Int] =
    App.checkThread()
    val r = Zone(dialog.Fl_choice2_n(toCString(text), toCString(button0), toCString(button1), toCString(button2)))
    Option.when(r >= 0)(r)
  def choice2(x: Int, y: Int, text: String, button0: String, button1: String, button2: String): Option[Int] =
    App.checkThread()
    val r = Zone(dialog.Fl_choice_n(x, y, toCString(text), toCString(button0), toCString(button1), toCString(button2)))
    Option.when(r >= 0)(r)
  def choice2Default(text: String, button0: String, button1: String, button2: String = ""): Option[Int] =
    choice2(text, button0, button1, button2)

  /** A text prompt. None if cancelled. */
  def input(text: String, default: String = ""): Option[String] =
    App.checkThread()
    Zone(copy(dialog.Fl_input2(toCString(text), toCString(default))))
  def input(x: Int, y: Int, text: String, default: String): Option[String] =
    App.checkThread()
    Zone(copy(dialog.Fl_input(x, y, toCString(text), toCString(default))))
  /** A prompt with a hidden-text field. None if cancelled. */
  def password(text: String, default: String = ""): Option[String] =
    App.checkThread()
    Zone(copy(dialog.Fl_password2(toCString(text), toCString(default))))
  def password(x: Int, y: Int, text: String, default: String): Option[String] =
    App.checkThread()
    Zone(copy(dialog.Fl_password(x, y, toCString(text), toCString(default))))
  def inputDefault(text: String, default: String): Option[String]    = input(text, default)
  def passwordDefault(text: String, default: String): Option[String] = password(text, default)

  // FLTK returns its own static buffer: copy it before anything else runs.
  private def copy(c: CString): Option[String] = if c == null then None else Some(fromCString(c))

  // ------------------------------------------------------------- colors --

  /** FLTK's color chooser dialog, starting at (r, g, b). The chosen color,
    * or None if cancelled.
    */
  def colorChooser(title: String, mode: ColorMode = ColorMode.Rgb, initial: (Int, Int, Int) = (255, 255, 255)): Option[(Int, Int, Int)] =
    App.checkThread()
    Zone {
      val c = alloc[CUnsignedChar](3)
      c(0) = initial._1.toUByte; c(1) = initial._2.toUByte; c(2) = initial._3.toUByte
      val ok = dialog.Fl_color_chooser(toCString(title), c, c + 1, c + 2, mode.code)
      Option.when(ok != 0)((c(0).toInt, c(1).toInt, c(2).toInt))
    }
  /** Like [[colorChooser]], but cancelling gives back `initial` (Rust's `color_chooser_with_default`). */
  def colorChooserWithDefault(title: String, mode: ColorMode, initial: (Int, Int, Int)): (Int, Int, Int) =
    colorChooser(title, mode, initial).getOrElse(initial)

  /** FLTK's 256-color palette popup (`fl_show_colormap`), under the mouse.
    * Returns the chosen color, or `old` if cancelled (Esc).
    *
    * Caution: unlike other dialogs it only ends on a click or a key, not when
    * its window is hidden (FLTK loops `while (!done) Fl::wait()`): hiding it
    * from code makes it spin until the user presses a key.
    */
  def showColormap(old: Color): Color =
    App.checkThread()
    Color(fltk.sys.draw.Fl_show_colormap(old.code.toUInt).toInt)

  // ------------------------------------------------------------- others --

  /** The system's alert sound (or a bell). */
  def beep(kind: BeepType = BeepType.Default): Unit = { App.checkThread(); dialog.Fl_beep(kind.code) }

  /** Title of the NEXT dialog only (copied). */
  def messageTitle(title: String): Unit = { App.checkThread(); Zone(dialog.Fl_message_title(toCString(title))) }
  /** Title of all dialogs without a [[messageTitle]] (copied). */
  def messageTitleDefault(title: String): Unit =
    App.checkThread(); Zone(dialog.Fl_message_title_default(toCString(title)))

  /** Whether dialogs open under the mouse (true, the default) or centered. */
  def hotspot: Boolean = { App.checkThread(); dialog.Fl_message_hotspot() != 0 }
  def hotspot_=(on: Boolean): Unit = { App.checkThread(); dialog.Fl_message_set_hotspot(if on then 1 else 0) }
  def setHotspot(on: Boolean): Unit = hotspot = on
  /** Font and size of the dialogs' message text. */
  def setFont(font: Font, size: Int): Unit = { App.checkThread(); dialog.Fl_message_set_font(font.code, size) }

  /** The icon box of the dialogs (FLTK-owned): change its look, e.g.
    * `messageIcon.foreach(_.color = Color.Red)`.
    */
  def messageIcon: Option[Widget] = { App.checkThread(); Widget.fromRaw(dialog.Fl_message_icon()) }

  // FLTK only keeps the pointer of the icon label until the next dialog: we
  // keep the C copy alive until it's replaced.
  private var iconLabelCopy: CString = null
  /** The icon's text ("!", "?", "i"...) for the NEXT dialog only. */
  def messageIconLabel(label: String): Unit =
    App.checkThread()
    val old = iconLabelCopy
    iconLabelCopy = mallocCString(label)
    dialog.Fl_message_icon_label(iconLabelCopy)
    if old != null then stdlib.free(old)

  /** Labels of the standard buttons (to translate them). cfltk copies them. */
  def noLabel: String     = { App.checkThread(); fromC(dialog.Fl_dialog_no_label()) }
  def yesLabel: String    = { App.checkThread(); fromC(dialog.Fl_dialog_yes_label()) }
  def okLabel: String     = { App.checkThread(); fromC(dialog.Fl_dialog_ok_label()) }
  def cancelLabel: String = { App.checkThread(); fromC(dialog.Fl_dialog_cancel_label()) }
  def closeLabel: String  = { App.checkThread(); fromC(dialog.Fl_dialog_close_label()) }
  def noLabel_=(s: String): Unit = setNoLabel(s)
  def setNoLabel(s: String): Unit     = { App.checkThread(); Zone(dialog.Fl_dialog_set_no_label(toCString(s))) }
  def yesLabel_=(s: String): Unit = setYesLabel(s)
  def setYesLabel(s: String): Unit    = { App.checkThread(); Zone(dialog.Fl_dialog_set_yes_label(toCString(s))) }
  def okLabel_=(s: String): Unit = setOkLabel(s)
  def setOkLabel(s: String): Unit     = { App.checkThread(); Zone(dialog.Fl_dialog_set_ok_label(toCString(s))) }
  def cancelLabel_=(s: String): Unit = setCancelLabel(s)
  def setCancelLabel(s: String): Unit = { App.checkThread(); Zone(dialog.Fl_dialog_set_cancel_label(toCString(s))) }
  def closeLabel_=(s: String): Unit = setCloseLabel(s)
  def setCloseLabel(s: String): Unit  = { App.checkThread(); Zone(dialog.Fl_dialog_set_close_label(toCString(s))) }
  private def fromC(c: CString): String = if c == null then "" else fromCString(c)

/** Mode of [[Dialog.colorChooser]]'s value fields. */
opaque type ColorMode = Int
object ColorMode:
  inline def apply(code: Int): ColorMode = code
  val Rgb: ColorMode  = 0
  val Byte: ColorMode = 1
  val Hex: ColorMode  = 2
  val Hsv: ColorMode  = 3
  extension (m: ColorMode) inline def code: Int = m

/** FLTK's HTML help viewer window (`Fl_Help_Dialog`), not modal. GUI thread
  * only. [[close]] deletes it.
  */
final class HelpDialog private (private var ptr: Ptr[fltk.sys.Fl_Help_Dialog]):
  private def p: Ptr[fltk.sys.Fl_Help_Dialog] =
    App.checkThread()
    if ptr == null then throw IllegalStateException("HelpDialog was closed")
    ptr
  def show(): Unit = dialog.Fl_Help_Dialog_show(p)
  def hide(): Unit = dialog.Fl_Help_Dialog_hide(p)
  /** Loads an HTML file; false if it couldn't be read. */
  def load(path: String): Boolean = { val q = p; Zone(dialog.Fl_Help_Dialog_load(q, toCString(path))) == 0 }
  /** The HTML shown (copied in both directions). */
  def value: Option[String] = { val c = dialog.Fl_Help_Dialog_value(p); Option.when(c != null)(fromCString(c)) }
  def value_=(html: String): Unit = { val q = p; Zone(dialog.Fl_Help_Dialog_set_value(q, toCString(html))) }
  def textSize: Int = dialog.Fl_Help_Dialog_text_size(p)
  def textSize_=(s: Int): Unit = dialog.Fl_Help_Dialog_set_text_size(p, s)
  def position(x: Int, y: Int): Unit = dialog.Fl_Help_Dialog_position(p, x, y)
  def resize(x: Int, y: Int, w: Int, h: Int): Unit = dialog.Fl_Help_Dialog_resize(p, x, y, w, h)
  def visible: Boolean = dialog.Fl_Help_Dialog_visible(p) != 0
  def shown: Boolean   = visible
  def x: Int = dialog.Fl_Help_Dialog_x(p)
  def y: Int = dialog.Fl_Help_Dialog_y(p)
  def w: Int = dialog.Fl_Help_Dialog_w(p)
  def h: Int = dialog.Fl_Help_Dialog_h(p)
  /** Deletes the dialog (and its window). Idempotent. */
  def close(): Unit =
    App.checkThread()
    if ptr != null then { dialog.Fl_Help_Dialog_delete(ptr); ptr = null }
  def isClosed: Boolean = ptr == null

object HelpDialog:
  def apply(): HelpDialog = { App.checkThread(); new HelpDialog(dialog.Fl_Help_Dialog_new()) }
  def apply(x: Int, y: Int, w: Int, h: Int): HelpDialog = { val d = apply(); d.resize(x, y, w, h); d }
