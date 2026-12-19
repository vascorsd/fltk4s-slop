package fltk

import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.sys.{valuator as V, button as B, input as I}

// Type-specific APIs of valuators (Rust's `fltk::valuator`) and buttons
// (`fltk::button`), mixed into the generated classes (tools/bindgen).
//
// FLTK's slider/dial/value-widget methods are non-virtual members of a base
// class (Fl_Slider, Fl_Dial, ...), so one C function serves every subclass:
// all of them start with that base at the same address.

/** Sliders and scrollbars (FLTK's `Fl_Slider` and subclasses). */
trait SliderLike extends Widget:
  private def slp = raw.asInstanceOf[Ptr[fltk.sys.Fl_Slider]]
  /** Size of the knob, as a fraction of the slider's length (0-1). */
  final def sliderSize: Float = V.Fl_Slider_slider_size(slp)
  final def sliderSize_=(f: Float): Unit = V.Fl_Slider_set_slider_size(slp, f)
  final def setSliderSize(f: Float): Unit = sliderSize = f
  /** Box of the knob (Rust's `slider_frame`). */
  final def sliderBox: BoxType = BoxType(V.Fl_Slider_slider_box(slp))
  final def sliderBox_=(b: BoxType): Unit = V.Fl_Slider_set_slider_box(slp, b.code)
  /** Sets value, knob size and range from a scrolled view: `pos` of the first
    * line shown, `windowSize` lines shown, lines `first` to `first + total`.
    */
  final def scrollValue(pos: Int, windowSize: Int, first: Int, total: Int): Int =
    V.Fl_Slider_scroll_value(slp, pos, windowSize, first, total)

trait SliderMethods extends SliderLike:
  self: Slider =>
trait NiceSliderMethods extends SliderLike:
  self: NiceSlider =>
trait FillSliderMethods extends SliderLike:
  self: FillSlider =>
trait HorSliderMethods extends SliderLike:
  self: HorSlider =>
trait HorFillSliderMethods extends SliderLike:
  self: HorFillSlider =>
trait HorNiceSliderMethods extends SliderLike:
  self: HorNiceSlider =>

/** Value sliders, value inputs and value outputs: they show their value as text. */
trait ValueTextLike extends Widget:
  // Fl_Value_Slider, Fl_Value_Input and Fl_Value_Output each have their own
  // text members, so each class gives its own functions.
  protected def getTextFont: Int
  protected def setTextFont(f: Int): Unit
  protected def getTextSize: Int
  protected def setTextSize(s: Int): Unit
  protected def getTextColor: UInt
  protected def setTextColor(c: UInt): Unit
  final def textFont: Font = Font(getTextFont)
  final def textFont_=(f: Font): Unit = setTextFont(f.code)
  final def textSize: Int = getTextSize
  final def textSize_=(s: Int): Unit = setTextSize(s)
  final def textColor: Color = Color(getTextColor.toInt)
  final def textColor_=(c: Color): Unit = setTextColor(c.code.toUInt)

trait ValueSliderMethods extends SliderLike, ValueTextLike:
  self: ValueSlider =>
  private def vp = raw.asInstanceOf[Ptr[fltk.sys.Fl_Value_Slider]]
  protected def getTextFont = V.Fl_Value_Slider_text_font(vp)
  protected def setTextFont(f: Int) = V.Fl_Value_Slider_set_text_font(vp, f)
  protected def getTextSize = V.Fl_Value_Slider_text_size(vp)
  protected def setTextSize(s: Int) = V.Fl_Value_Slider_set_text_size(vp, s)
  protected def getTextColor = V.Fl_Value_Slider_text_color(vp)
  protected def setTextColor(c: UInt) = V.Fl_Value_Slider_set_text_color(vp, c)

trait HorValueSliderMethods extends SliderLike, ValueTextLike:
  self: HorValueSlider =>
  private def vp = raw.asInstanceOf[Ptr[fltk.sys.Fl_Hor_Value_Slider]]
  protected def getTextFont = V.Fl_Hor_Value_Slider_text_font(vp)
  protected def setTextFont(f: Int) = V.Fl_Hor_Value_Slider_set_text_font(vp, f)
  protected def getTextSize = V.Fl_Hor_Value_Slider_text_size(vp)
  protected def setTextSize(s: Int) = V.Fl_Hor_Value_Slider_set_text_size(vp, s)
  protected def getTextColor = V.Fl_Hor_Value_Slider_text_color(vp)
  protected def setTextColor(c: UInt) = V.Fl_Hor_Value_Slider_set_text_color(vp, c)

trait ValueInputMethods extends ValueTextLike:
  self: ValueInput =>
  private def vp = raw.asInstanceOf[Ptr[fltk.sys.Fl_Value_Input]]
  protected def getTextFont = V.Fl_Value_Input_text_font(vp)
  protected def setTextFont(f: Int) = V.Fl_Value_Input_set_text_font(vp, f)
  protected def getTextSize = V.Fl_Value_Input_text_size(vp)
  protected def setTextSize(s: Int) = V.Fl_Value_Input_set_text_size(vp, s)
  protected def getTextColor = V.Fl_Value_Input_text_color(vp)
  protected def setTextColor(c: UInt) = V.Fl_Value_Input_set_text_color(vp, c)
  /** "Soft" bounds: dragging may go past min/max (off by default; FLTK's
    * header says otherwise, its constructor sets 0). Typed values are never
    * clamped (`Fl_Value_Input::input_cb`).
    */
  def soft: Boolean = V.Fl_Value_Input_soft(vp) != 0
  def soft_=(on: Boolean): Unit = V.Fl_Value_Input_set_soft(vp, (if on then 1 else 0).toByte)

trait ValueOutputMethods extends ValueTextLike:
  self: ValueOutput =>
  private def vp = raw.asInstanceOf[Ptr[fltk.sys.Fl_Value_Output]]
  protected def getTextFont = V.Fl_Value_Output_text_font(vp)
  protected def setTextFont(f: Int) = V.Fl_Value_Output_set_text_font(vp, f)
  protected def getTextSize = V.Fl_Value_Output_text_size(vp)
  protected def setTextSize(s: Int) = V.Fl_Value_Output_set_text_size(vp, s)
  protected def getTextColor = V.Fl_Value_Output_text_color(vp)
  protected def setTextColor(c: UInt) = V.Fl_Value_Output_set_text_color(vp, c)

/** Dials (FLTK's `Fl_Dial`, `Fl_Line_Dial`, `Fl_Fill_Dial`). */
trait DialLike extends Widget:
  private def dp = raw.asInstanceOf[Ptr[fltk.sys.Fl_Dial]]
  /** Angles (degrees, clockwise from 6 o'clock) of the minimum and maximum. */
  final def angles: (Int, Int) = (V.Fl_Dial_angle1(dp).toInt, V.Fl_Dial_angle2(dp).toInt)
  final def setAngles(min: Int, max: Int): Unit =
    val q = dp
    V.Fl_Dial_set_angle1(q, min.toShort)
    V.Fl_Dial_set_angle2(q, max.toShort)

trait DialMethods extends DialLike:
  self: Dial =>
trait LineDialMethods extends DialLike:
  self: LineDial =>
trait FillDialMethods extends DialLike:
  self: FillDial =>

trait ScrollbarMethods extends SliderLike:
  self: Scrollbar =>
  private def sbp = raw.asInstanceOf[Ptr[fltk.sys.Fl_Scrollbar]]
  /** How far the arrows move (in value units). */
  def linesize: Int = V.Fl_Scrollbar_linesize(sbp)
  def linesize_=(n: Int): Unit = V.Fl_Scrollbar_set_linesize(sbp, n)
  def setLinesize(n: Int): Unit = linesize = n

// --- buttons ----------------------------------------------------------------

/** Rust's `toggle(on)` / `is_toggled` for two-state buttons (FLTK's `value`).
  * Note: on a radio button, `toggle(true)` doesn't turn its siblings off;
  * only a user's click does (cfltk doesn't bind `Fl_Button::setonly`).
  */
trait Toggles extends ButtonExt:
  final def toggle(on: Boolean): Unit = value = on

trait ToggleButtonMethods extends Toggles:
  self: ToggleButton =>
trait RadioButtonMethods extends Toggles:
  self: RadioButton =>
trait RoundButtonMethods extends Toggles:
  self: RoundButton =>
trait RadioRoundButtonMethods extends Toggles:
  self: RadioRoundButton =>
trait RadioLightButtonMethods extends Toggles:
  self: RadioLightButton =>

trait CheckButtonMethods:
  self: CheckButton =>
  def isChecked: Boolean = B.Fl_Check_Button_is_checked(raw.asInstanceOf[Ptr[fltk.sys.Fl_Check_Button]]) != 0
  def setChecked(on: Boolean): Unit =
    B.Fl_Check_Button_set_checked(raw.asInstanceOf[Ptr[fltk.sys.Fl_Check_Button]], if on then 1 else 0)
  def checked: Boolean = isChecked
  def checked_=(on: Boolean): Unit = setChecked(on)

trait LightButtonMethods:
  self: LightButton =>
  def isOn: Boolean = B.Fl_Light_Button_is_on(raw.asInstanceOf[Ptr[fltk.sys.Fl_Light_Button]]) != 0
  def turnOn(on: Boolean): Unit = B.Fl_Light_Button_turn_on(raw.asInstanceOf[Ptr[fltk.sys.Fl_Light_Button]], if on then 1 else 0)

trait ShortcutButtonMethods:
  self: ShortcutButton =>
  private def sp = raw.asInstanceOf[Ptr[fltk.sys.Fl_Shortcut_Button]]
  /** The shortcut a "reset" goes back to. */
  def defaultValue: Shortcut = Shortcut(B.Fl_Shortcut_Button_default_value(sp))
  def defaultValue_=(s: Shortcut): Unit = B.Fl_Shortcut_Button_set_default_value(sp, s.code)
  def defaultClear(): Unit = B.Fl_Shortcut_Button_default_clear(sp)

trait FileInputMethods:
  self: FileInput =>
  /** Box of the path buttons (Rust's `down_frame`). */
  def downBox: BoxType = BoxType(I.Fl_File_Input_down_box(raw.asInstanceOf[Ptr[fltk.sys.Fl_File_Input]]))
  def downBox_=(b: BoxType): Unit = I.Fl_File_Input_set_down_box(raw.asInstanceOf[Ptr[fltk.sys.Fl_File_Input]], b.code)
