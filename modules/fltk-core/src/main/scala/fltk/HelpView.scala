package fltk

import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.sys.{misc as m, Fl_Help_View}

/** Mixed into the generated `HelpView` (FLTK's `Fl_Help_View`): a simple
  * HTML viewer (a subset of HTML 2, with links and images).
  */
trait HelpViewMethods:
  self: HelpView =>
  private def hp: Ptr[Fl_Help_View] = raw.asInstanceOf[Ptr[Fl_Help_View]]

  /** The HTML shown (FLTK copies it). */
  def value: Option[String] = NativeStrings.borrowed(m.Fl_Help_View_value(hp))
  def value_=(html: String): Unit = { val q = hp; Zone(m.Fl_Help_View_set_value(q, toCString(html))) }
  /** Loads an HTML file (relative links resolve from its directory). Throws IOException on failure. */
  def load(path: String): Unit =
    val q = hp
    if Zone(m.Fl_Help_View_load(q, toCString(path))) != 0 then throw java.io.IOException(s"cannot load '$path'")
  /** Directory / file of the loaded file. */
  def directory: Option[String] = NativeStrings.borrowed(m.Fl_Help_View_directory(hp))
  def filename: Option[String] = NativeStrings.borrowed(m.Fl_Help_View_filename(hp))
  /** Position of `s` in the text, searching from `start`; None if not found. */
  def find(s: String, start: Int = 0): Option[Int] =
    val q = hp
    Zone(m.Fl_Help_View_find(q, toCString(s), start)) match
      case -1 => None
      case i  => Some(i)
  def clearSelection(): Unit = m.Fl_Help_View_clear_selection(hp)
  def selectAll(): Unit = m.Fl_Help_View_select_all(hp)
  /** First visible line, in pixels from the top. */
  def topLine: Int = m.Fl_Help_View_topline(hp)
  def topLine_=(px: Int): Unit = m.Fl_Help_View_set_topline2(hp, px)
  /** Scrolls to the anchor `name` (`<a name=...>`). */
  def scrollToAnchor(name: String): Unit = { val q = hp; Zone(m.Fl_Help_View_set_topline(q, toCString(name))) }
  def leftLine: Int = m.Fl_Help_View_leftline(hp)
  def leftLine_=(px: Int): Unit = m.Fl_Help_View_set_leftline(hp, px)
  def textColor: Color = Color(m.Fl_Help_View_text_color(hp).toInt)
  def textColor_=(c: Color): Unit = m.Fl_Help_View_set_text_color(hp, c.code.toUInt)
  def textFont: Font = Font(m.Fl_Help_View_text_font(hp))
  def textFont_=(f: Font): Unit = m.Fl_Help_View_set_text_font(hp, f.code)
  def textSize: Int = m.Fl_Help_View_text_size(hp)
  def textSize_=(s: Int): Unit = m.Fl_Help_View_set_text_size(hp, s)
  def scrollbarSize: Int = m.Fl_Help_View_scrollbar_size(hp)
  def scrollbarSize_=(px: Int): Unit = m.Fl_Help_View_set_scrollbar_size(hp, px)
