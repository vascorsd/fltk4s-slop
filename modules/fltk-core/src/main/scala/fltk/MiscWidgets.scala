package fltk

import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.sys.misc as M

// Type-specific APIs of Rust's `fltk::misc` widgets (Spinner, Chart,
// Progress, InputChoice) and FLTK's global tooltip settings. Mixed into the
// generated classes (tools/bindgen).

/** A number field with up/down arrows (FLTK's `Fl_Spinner`). */
trait SpinnerMethods:
  self: Spinner =>
  private def sp = raw.asInstanceOf[Ptr[fltk.sys.Fl_Spinner]]
  def value: Double = M.Fl_Spinner_value(sp)
  def value_=(v: Double): Unit = M.Fl_Spinner_set_value(sp, v)
  def minimum: Double = M.Fl_Spinner_minimum(sp)
  def minimum_=(v: Double): Unit = M.Fl_Spinner_set_minimum(sp, v)
  def maximum: Double = M.Fl_Spinner_maximum(sp)
  def maximum_=(v: Double): Unit = M.Fl_Spinner_set_maximum(sp, v)
  def setRange(min: Double, max: Double): Unit = M.Fl_Spinner_set_range(sp, min, max)
  def step: Double = M.Fl_Spinner_step(sp)
  def step_=(s: Double): Unit = M.Fl_Spinner_set_step(sp, s)
  def setStep(s: Double): Unit = step = s
  /** Max number of characters of the text field. */
  def maximumSize: Int = M.Fl_Spinner_maxsize(sp)
  def maximumSize_=(n: Int): Unit = M.Fl_Spinner_set_maxsize(sp, n)
  def textFont: Font = Font(M.Fl_Spinner_text_font(sp))
  def textFont_=(f: Font): Unit = M.Fl_Spinner_set_text_font(sp, f.code)
  def textSize: Int = M.Fl_Spinner_text_size(sp)
  def textSize_=(s: Int): Unit = M.Fl_Spinner_set_text_size(sp, s)
  def textColor: Color = Color(M.Fl_Spinner_text_color(sp).toInt)
  def textColor_=(c: Color): Unit = M.Fl_Spinner_set_text_color(sp, c.code.toUInt)
  /** Whether going past the maximum wraps to the minimum (and back). */
  def wrap: Boolean = M.Fl_Spinner_wrap(sp) != 0
  def wrap_=(on: Boolean): Unit = M.Fl_Spinner_set_wrap(sp, if on then 1 else 0)

/** Bar/line/pie charts (FLTK's `Fl_Chart`). Entries are indexed from 1, as
  * in FLTK (`insert`/`replace`); labels are copied.
  */
trait ChartMethods:
  self: Chart =>
  private def cp = raw.asInstanceOf[Ptr[fltk.sys.Fl_Chart]]
  def clear(): Unit = M.Fl_Chart_clear(cp)
  def add(value: Double, label: String, color: Color): Unit =
    val q = cp
    Zone(M.Fl_Chart_add(q, value, toCString(label), color.code.toUInt))
  /** Inserts before entry `index` (1-based; `size + 1` appends). */
  def insert(index: Int, value: Double, label: String, color: Color): Unit =
    val q = cp
    Zone(M.Fl_Chart_insert(q, index, value, toCString(label), color.code.toUInt))
  /** Replaces entry `index` (1-based). */
  def replace(index: Int, value: Double, label: String, color: Color): Unit =
    val q = cp
    Zone(M.Fl_Chart_replace(q, index, value, toCString(label), color.code.toUInt))
  /** The value range drawn (unless autosize). */
  def bounds: (Double, Double) =
    val q = cp
    Zone { val a = alloc[CDouble](2); M.Fl_Chart_bounds(q, a, a + 1); (a(0), a(1)) }
  def setBounds(min: Double, max: Double): Unit = M.Fl_Chart_set_bounds(cp, min, max)
  /** Number of entries. */
  def size: Int = M.Fl_Chart_size(cp)
  /** Max number of entries kept (older ones are dropped); 0 = unlimited. */
  def maximumSize: Int = M.Fl_Chart_maxsize(cp)
  def maximumSize_=(n: Int): Unit = M.Fl_Chart_set_maxsize(cp, n)
  def textFont: Font = Font(M.Fl_Chart_text_font(cp))
  def textFont_=(f: Font): Unit = M.Fl_Chart_set_text_font(cp, f.code)
  def textSize: Int = M.Fl_Chart_text_size(cp)
  def textSize_=(s: Int): Unit = M.Fl_Chart_set_text_size(cp, s)
  def textColor: Color = Color(M.Fl_Chart_text_color(cp).toInt)
  def textColor_=(c: Color): Unit = M.Fl_Chart_set_text_color(cp, c.code.toUInt)
  /** Whether the bounds follow the values. */
  def autosize: Boolean = M.Fl_Chart_is_autosize(cp) != 0
  def autosize_=(on: Boolean): Unit = M.Fl_Chart_make_autosize(cp, if on then 1 else 0)
  def chartType: ChartType = ChartType(typeCode)
  def chartType_=(t: ChartType): Unit = { typeCode = t.code; redraw() }

/** A progress bar (FLTK's `Fl_Progress`). */
trait ProgressMethods:
  self: Progress =>
  private def pp = raw.asInstanceOf[Ptr[fltk.sys.Fl_Progress]]
  def value: Double = M.Fl_Progress_value(pp)
  def value_=(v: Double): Unit = M.Fl_Progress_set_value(pp, v)
  def minimum: Double = M.Fl_Progress_minimum(pp)
  def minimum_=(v: Double): Unit = M.Fl_Progress_set_minimum(pp, v)
  def maximum: Double = M.Fl_Progress_maximum(pp)
  def maximum_=(v: Double): Unit = M.Fl_Progress_set_maximum(pp, v)
  def setRange(min: Double, max: Double): Unit = { minimum = min; maximum = max }

/** A text field with a drop-down list of choices (FLTK's `Fl_Input_Choice`). */
trait InputChoiceMethods:
  self: InputChoice =>
  private def ip = raw.asInstanceOf[Ptr[fltk.sys.Fl_Input_Choice]]
  /** Adds a choice (a menu path: '/' makes submenus; the text is copied). */
  def add(choice: String): Unit = { val q = ip; Zone(M.Fl_Input_Choice_add(q, toCString(choice))) }
  /** Removes all choices. */
  def clear(): Unit = M.Fl_Input_Choice_clear(ip)
  /** The text in the field. */
  def value: String = { val c = M.Fl_Input_Choice_value(ip); if c == null then "" else fromCString(c) }
  def value_=(s: String): Unit = { val q = ip; Zone(M.Fl_Input_Choice_set_value(q, toCString(s))) }
  /** Index of the chosen menu item, -1 if none. */
  def valueIndex: Int = M.Fl_Input_Choice_value2(ip)
  /** Picks menu item `i` (its text goes into the field). */
  def valueIndex_=(i: Int): Unit = M.Fl_Input_Choice_set_value2(ip, i)
  /** The text field (FLTK-owned: no handle/draw hooks). */
  def input: Input = Widget.fromRaw(M.Fl_Input_Choice_input(ip)).get.asInstanceOf[Input]
  /** The drop-down button (FLTK-owned: no handle/draw hooks). */
  def menuButton: MenuButton = Widget.fromRaw(M.Fl_Input_Choice_menu_button(ip)).get.asInstanceOf[MenuButton]
  def downBox: BoxType = BoxType(M.Fl_Input_Choice_down_box(ip))
  def downBox_=(b: BoxType): Unit = M.Fl_Input_Choice_set_down_box(ip, b.code)
  def textFont: Font = Font(M.Fl_Input_Choice_text_font(ip))
  def textFont_=(f: Font): Unit = M.Fl_Input_Choice_set_text_font(ip, f.code)
  def textSize: Int = M.Fl_Input_Choice_text_size(ip)
  def textSize_=(s: Int): Unit = M.Fl_Input_Choice_set_text_size(ip, s)
  def textColor: Color = Color(M.Fl_Input_Choice_text_color(ip).toInt)
  def textColor_=(c: Color): Unit = M.Fl_Input_Choice_set_text_color(ip, c.code.toUInt)

/** FLTK's global tooltip settings (`Fl_Tooltip`). GUI thread only. A
  * widget's own tooltip text is `Widget.tooltip`.
  */
object Tooltip:
  private inline def ck[A](inline a: A): A = { App.checkThread(); a }
  /** Seconds before a tooltip shows. */
  def delay: Float = ck(M.Fl_Tooltip_delay())
  def delay_=(s: Float): Unit = ck(M.Fl_Tooltip_set_delay(s))
  /** Seconds a tooltip stays. */
  def hideDelay: Float = ck(M.Fl_Tooltip_hidedelay())
  def hideDelay_=(s: Float): Unit = ck(M.Fl_Tooltip_set_hidedelay(s))
  /** Seconds before the next tooltip shows while one is showing. */
  def hoverDelay: Float = ck(M.Fl_Tooltip_hoverdelay())
  def hoverDelay_=(s: Float): Unit = ck(M.Fl_Tooltip_set_hoverdelay(s))
  def enabled: Boolean = ck(M.Fl_Tooltip_enabled() != 0)
  def enable(on: Boolean = true): Unit = ck(M.Fl_Tooltip_enable(if on then 1 else 0))
  def disable(): Unit = ck(M.Fl_Tooltip_disable())
  def font: Font = ck(Font(M.Fl_Tooltip_font()))
  def font_=(f: Font): Unit = ck(M.Fl_Tooltip_set_font(f.code))
  def fontSize: Int = ck(M.Fl_Tooltip_font_size())
  def fontSize_=(s: Int): Unit = ck(M.Fl_Tooltip_set_font_size(s))
  def color: Color = ck(Color(M.Fl_Tooltip_color()))
  def color_=(c: Color): Unit = ck(M.Fl_Tooltip_set_color(c.code.toUInt))
  def textColor: Color = ck(Color(M.Fl_Tooltip_text_color()))
  def textColor_=(c: Color): Unit = ck(M.Fl_Tooltip_set_text_color(c.code.toUInt))
  def marginWidth: Int = ck(M.Fl_Tooltip_margin_width())
  def marginWidth_=(v: Int): Unit = ck(M.Fl_Tooltip_set_margin_width(v))
  def marginHeight: Int = ck(M.Fl_Tooltip_margin_height())
  def marginHeight_=(v: Int): Unit = ck(M.Fl_Tooltip_set_margin_height(v))
  /** Max width of a tooltip before its text wraps. */
  def wrapWidth: Int = ck(M.Fl_Tooltip_wrap_width())
  def wrapWidth_=(v: Int): Unit = ck(M.Fl_Tooltip_set_wrap_width(v))
  /** The widget whose tooltip is showing (or about to). */
  def currentWidget: Option[Widget] = ck(Widget.fromRaw(M.Fl_Tooltip_current_widget()))
  /** Makes `w` the tooltip's current widget without showing its tooltip,
    * as if the mouse had entered it (stops a tooltip popping up again after
    * a modal window closes). None hides the tooltip. FLTK's `Fl_Tooltip::current`.
    */
  def setCurrent(w: Option[Widget]): Unit = ck(M.Fl_Tooltip_current(w.fold(null)(_.widgetPtr)))
  /** The tooltip window, while one is shown. */
  def currentWindow: Option[WindowExt] = ck(Widget.fromRawWindow(M.Fl_Tooltip_current_window()))
