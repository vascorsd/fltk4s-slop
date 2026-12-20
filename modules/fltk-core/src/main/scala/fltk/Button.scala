package fltk

import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.ops.{ButtonOps, InputOps, ValuatorOps}

/** Buttons (Rust's `ButtonExt`): Button, CheckButton, RadioButton,
  * ToggleButton, LightButton, RoundButton, ReturnButton, RepeatButton...
  */
trait ButtonExt extends Widget:
  private[fltk] def buttonOps: ButtonOps

  /** On/off state of toggle, check and radio buttons. */
  final def value: Boolean = buttonOps.value(p) != 0
  final def value_=(on: Boolean): Unit = buttonOps.set_value(p, if on then 1 else 0)
  final def isToggled: Boolean = value
  final def setToggled(on: Boolean): Unit = value = on
  /** Turns it off; true if it was on. */
  final def clear(): Boolean = buttonOps.clear(p) != 0
  /** Keyboard shortcut that presses the button. */
  final def shortcut: Shortcut = Shortcut(buttonOps.shortcut(p))
  final def shortcut_=(s: Shortcut): Unit = buttonOps.set_shortcut(p, s.code)
  /** Box used while pressed. */
  final def downBox: BoxType = BoxType(buttonOps.down_box(p))
  final def downBox_=(b: BoxType): Unit = buttonOps.set_down_box(p, b.code)
  /** Compact look for check/radio buttons in tight layouts. */
  final def compact: Boolean = buttonOps.compact(p) != 0.toUByte
  final def compact_=(on: Boolean): Unit = buttonOps.set_compact(p, (if on then 1 else 0).toUByte)

/** Text inputs and outputs (Rust's `InputExt`): Input, IntInput, FloatInput,
  * MultilineInput, SecretInput, FileInput, Output, MultilineOutput.
  */
trait InputExt extends Widget:
  private[fltk] def inputOps: InputOps

  final def value: String = str(inputOps.value(p))
  final def value_=(s: String): Unit = { val q = p; Zone { val c = toCString(s); inputOps.set_value(q, c) }; () }
  /** Max number of characters (bytes) accepted. */
  final def maximumSize: Int = inputOps.maximum_size(p)
  final def maximumSize_=(n: Int): Unit = inputOps.set_maximum_size(p, n)
  /** Cursor position (byte index). */
  final def position: Int = inputOps.position(p)
  final def position_=(i: Int): Unit = { inputOps.set_position(p, i); () }
  /** Other end of the selection (byte index). */
  final def mark: Int = inputOps.mark(p)
  final def mark_=(i: Int): Unit = { inputOps.set_mark(p, i); () }
  /** Replaces bytes [from, to) with `text`. */
  final def replace(from: Int, to: Int, text: String): Unit =
    val q = p
    Zone { val c = toCString(text); inputOps.replace(q, from, to, c, strlenBytes(text)) }; ()
  /** Inserts at the cursor, replacing the selection. */
  final def insert(text: String): Unit =
    val q = p
    Zone { val c = toCString(text); inputOps.insert(q, c, strlenBytes(text)) }; ()
  final def append(text: String, keepSelection: Boolean = false): Unit =
    val q = p
    Zone { val c = toCString(text); inputOps.append(q, c, strlenBytes(text), (if keepSelection then 1 else 0).toByte) }; ()
  /** Copies the selection: to the clipboard (true) or the selection buffer. */
  final def copy(toClipboard: Boolean = true): Boolean = inputOps.copy(p, if toClipboard then 1 else 0) != 0
  final def undo(): Boolean    = inputOps.undo(p) != 0
  final def copyCuts(): Boolean = inputOps.copy_cuts(p) != 0
  final def textFont: Font = Font(inputOps.text_font(p))
  final def textFont_=(f: Font): Unit = inputOps.set_text_font(p, f.code)
  final def textSize: Int = inputOps.text_size(p)
  final def textSize_=(n: Int): Unit = inputOps.set_text_size(p, n)
  final def textColor: Color = Color(inputOps.text_color(p).toInt)
  final def textColor_=(c: Color): Unit = inputOps.set_text_color(p, c.code.toUInt)
  final def cursorColor: Color = Color(inputOps.cursor_color(p).toInt)
  final def cursorColor_=(c: Color): Unit = inputOps.set_cursor_color(p, c.code.toUInt)
  final def readonly: Boolean = inputOps.readonly(p) != 0
  final def readonly_=(on: Boolean): Unit = inputOps.set_readonly(p, if on then 1 else 0)
  final def wrap: Boolean = inputOps.wrap(p) != 0
  final def wrap_=(on: Boolean): Unit = inputOps.set_wrap(p, if on then 1 else 0)
  /** Whether Tab moves the focus (true) or is typed (multiline inputs). */
  final def tabNav: Boolean = inputOps.tab_nav(p) != 0
  final def tabNav_=(on: Boolean): Unit = inputOps.set_tab_nav(p, if on then 1 else 0)

/** Number pickers (Rust's `ValuatorExt`): sliders, dials, counters, rollers,
  * scrollbars, value inputs/outputs, adjusters.
  */
trait ValuatorExt extends Widget:
  private[fltk] def valuatorOps: ValuatorOps

  final def value: Double = valuatorOps.value(p)
  /** Sets the value; FLTK redraws only if it changed. */
  final def value_=(v: Double): Unit = { valuatorOps.set_value(p, v); () }
  final def minimum: Double = valuatorOps.minimum(p)
  final def minimum_=(v: Double): Unit = valuatorOps.set_minimum(p, v)
  final def maximum: Double = valuatorOps.maximum(p)
  final def maximum_=(v: Double): Unit = valuatorOps.set_maximum(p, v)
  /** Sets minimum and maximum. */
  final def setRange(min: Double, max: Double): Unit = valuatorOps.set_range(p, min, max)
  /** Same as setRange; FLTK's `bounds`. */
  final def setBounds(a: Double, b: Double): Unit = valuatorOps.set_bounds(p, a, b)
  final def step: Double = valuatorOps.step(p)
  /** Values are rounded to multiples of `a / b`. */
  final def setStep(a: Double, b: Int = 1): Unit = valuatorOps.set_step(p, a, b)
  /** Values are rounded to multiples of `s`. Like FLTK's `step(double)`
    * (src/Fl_Valuator.cxx), `s` is stored as a fraction A / 10^n, so a step
    * of 0.1 rounds exactly. cfltk binds only `step(a, b)`.
    */
  final def step_=(s: Double): Unit =
    val v = math.abs(s)
    var a = math.rint(v); var b = 1
    while math.abs(v - a / b) > 4.66e-10 && b <= Int.MaxValue / 10 do { b *= 10; a = math.rint(v * b) }
    setStep(a, b)
  /** Rounds to 10^-digits. */
  final def setPrecision(digits: Int): Unit = valuatorOps.set_precision(p, digits) // FLTK has no getter
  /** The value as text, as the widget would show it. */
  final def format: String =
    val q = p
    Zone { val buf = alloc[CChar](128); valuatorOps.format(q, buf); fromCString(buf) }
  final def round(v: Double): Double = valuatorOps.round(p, v)
  final def clamp(v: Double): Double = valuatorOps.clamp(p, v)
  /** `v` moved by `n` steps. */
  final def increment(v: Double, n: Int): Double = valuatorOps.increment(p, v, n)

/** Byte length of `s` in UTF-8 (what FLTK's lengths count). */
private[fltk] def strlenBytes(s: String): Int = s.getBytes(java.nio.charset.StandardCharsets.UTF_8).length
