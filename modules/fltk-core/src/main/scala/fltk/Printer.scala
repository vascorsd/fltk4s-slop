package fltk

import scala.scalanative.unsafe.*

import fltk.sys.{printer as pr, Fl_Printer}

final class PrinterException(msg: String) extends RuntimeException(msg)

/** Prints widgets (FLTK's `Fl_Printer`, Rust's `printer::Printer`): while a
  * page is open, drawing (and `printWidget`) goes to the printer.
  * {{{
  * Using(Printer()) { p =>
  *   if p.beginJob(1).isDefined then
  *     p.beginPage(); p.printWidget(w, 20, 20); p.endPage(); p.endJob()
  * }
  * }}}
  * Not a widget: `close()` it. GUI thread only.
  */
final class Printer private (ptr0: Ptr[Fl_Printer]) extends AutoCloseable:
  private var closed = false
  private def p: Ptr[Fl_Printer] =
    App.checkThread()
    if closed then throw IllegalStateException("Printer was closed")
    ptr0
  def raw: Ptr[Fl_Printer] = p

  /** Shows the print dialog (a nested event loop). Some((fromPage, toPage))
    * (0 when not chosen) if the job started, None if the user cancelled.
    * Throws PrinterException if printing isn't possible.
    */
  def beginJob(pageCount: Int = 0): Option[(Int, Int)] =
    val q = p
    Zone {
      val a = alloc[CInt](2)
      pr.Fl_Printer_begin_job(q, pageCount, a, a + 1, null) match
        case 0 => Some((a(0), a(1)))
        case 1 => None
        case n => throw PrinterException(s"cannot start the print job (error $n)")
    }
  def beginPage(): Unit = if pr.Fl_Printer_begin_page(p) != 0 then throw PrinterException("begin_page failed")
  def endPage(): Unit = if pr.Fl_Printer_end_page(p) != 0 then throw PrinterException("end_page failed")
  def endJob(): Unit = pr.Fl_Printer_end_job(p)
  /** (width, height) of the printable area, in points. */
  def printableRect: (Int, Int) =
    val q = p
    Zone { val a = alloc[CInt](2); pr.Fl_Printer_printable_rect(q, a, a + 1); (a(0), a(1)) }
  /** (left, top, right, bottom) margins. */
  def margins: (Int, Int, Int, Int) =
    val q = p
    Zone { val a = alloc[CInt](4); pr.Fl_Printer_margins(q, a, a + 1, a + 2, a + 3); (a(0), a(1), a(2), a(3)) }
  def origin: (Int, Int) =
    val q = p
    Zone { val a = alloc[CInt](2); pr.Fl_Printer_origin(q, a, a + 1); (a(0), a(1)) }
  def setOrigin(x: Int, y: Int): Unit = pr.Fl_Printer_set_origin(p, x, y)
  def scale(sx: Float, sy: Float): Unit = pr.Fl_Printer_scale(p, sx, sy)
  def rotate(degrees: Float): Unit = pr.Fl_Printer_rotate(p, degrees)
  def translate(x: Int, y: Int): Unit = pr.Fl_Printer_translate(p, x, y)
  def untranslate(): Unit = pr.Fl_Printer_untranslate(p)
  /** Makes it the current drawing surface. */
  def setCurrent(): Unit = pr.Fl_Printer_set_current(p)
  def isCurrent: Boolean = pr.Fl_Printer_is_current(p) != 0
  /** Draws `w` (and its children) at (dx, dy) of the page. */
  def printWidget(w: Widget, dx: Int = 0, dy: Int = 0): Unit = pr.Fl_Printer_print_widget(p, w.raw.asInstanceOf[Ptr[Byte]], dx, dy)
  /** Prints a window with its decorations. */
  def printWindow(w: WindowExt, xOffset: Int = 0, yOffset: Int = 0): Unit =
    pr.Fl_Printer_print_window(p, w.raw.asInstanceOf[Ptr[Byte]], xOffset, yOffset)

  def close(): Unit =
    App.checkThread()
    if !closed then { closed = true; pr.Fl_Printer_delete(ptr0) }

object Printer:
  def apply(): Printer =
    App.checkThread()
    val q = pr.Fl_Printer_new()
    if q == null then throw PrinterException("cannot create a printer")
    new Printer(q)

  // The print dialog's texts (FLTK keeps the pointers: copied and kept forever).
  private def keep(s: String)(f: CString => Unit): Unit = { App.checkThread(); f(NativeStrings.strdup(s)) }
  def setDialogTitle(s: String): Unit        = keep(s)(pr.Fl_Printer_set_dialog_title)
  def setDialogPrinter(s: String): Unit      = keep(s)(pr.Fl_Printer_set_dialog_printer)
  def setDialogRange(s: String): Unit        = keep(s)(pr.Fl_Printer_set_dialog_range)
  def setDialogCopies(s: String): Unit       = keep(s)(pr.Fl_Printer_set_dialog_copies)
  def setDialogAll(s: String): Unit          = keep(s)(pr.Fl_Printer_set_dialog_all)
  def setDialogPages(s: String): Unit        = keep(s)(pr.Fl_Printer_set_dialog_pages)
  def setDialogFrom(s: String): Unit         = keep(s)(pr.Fl_Printer_set_dialog_from)
  def setDialogTo(s: String): Unit           = keep(s)(pr.Fl_Printer_set_dialog_to)
  def setDialogProperties(s: String): Unit   = keep(s)(pr.Fl_Printer_set_dialog_properties)
  def setDialogCopyNo(s: String): Unit       = keep(s)(pr.Fl_Printer_set_dialog_copyNo)
  def setDialogPrintButton(s: String): Unit  = keep(s)(pr.Fl_Printer_set_dialog_print_button)
  def setDialogCancelButton(s: String): Unit = keep(s)(pr.Fl_Printer_set_dialog_cancel_button)
  def setDialogPrintToFile(s: String): Unit  = keep(s)(pr.Fl_Printer_set_dialog_print_to_file)
  def setPropertyTitle(s: String): Unit      = keep(s)(pr.Fl_Printer_set_property_title)
  def setPropertyPagesize(s: String): Unit   = keep(s)(pr.Fl_Printer_set_property_pagesize)
  def setPropertyMode(s: String): Unit       = keep(s)(pr.Fl_Printer_set_property_mode)
  def setPropertyUse(s: String): Unit        = keep(s)(pr.Fl_Printer_set_property_use)
  def setPropertySave(s: String): Unit       = keep(s)(pr.Fl_Printer_set_property_save)
  def setPropertyCancel(s: String): Unit     = keep(s)(pr.Fl_Printer_set_property_cancel)
