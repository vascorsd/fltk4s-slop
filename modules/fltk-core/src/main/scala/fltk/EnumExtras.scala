package fltk

import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.sys.fl

// Hand-written additions to the generated constants in enums.scala. The
// generated companions extend these traits, so the extension methods here are
// in implicit scope: `Color.Red.darker` needs no import.

trait BoxTypeExtras:
  extension (b: BoxType)
    /** Width of the box's left border: where the inside starts (`Fl::box_dx`). */
    def dx: Int = fl.Fl_box_dx(b.code)
    /** Height of the box's top border (`Fl::box_dy`). */
    def dy: Int = fl.Fl_box_dy(b.code)
    /** Left plus right border: the inside is `w - dw` wide (`Fl::box_dw`). */
    def dw: Int = fl.Fl_box_dw(b.code)
    /** Top plus bottom border: the inside is `h - dh` high (`Fl::box_dh`). */
    def dh: Int = fl.Fl_box_dh(b.code)

trait ColorExtras:
  /** A true-color value (FLTK's `fl_rgb_color`: 0xRRGGBB00; black is index 56). */
  def rgb(r: Int, g: Int, b: Int): Color =
    if r == 0 && g == 0 && b == 0 then Color.Black
    else Color(((r & 0xff) << 24) | ((g & 0xff) << 16) | ((b & 0xff) << 8))
  /** From 0xRRGGBB. */
  def fromHex(rgbHex: Int): Color = rgb((rgbHex >> 16) & 0xff, (rgbHex >> 8) & 0xff, rgbHex & 0xff)
  /** From "#rrggbb" or "rrggbb". */
  def fromHexString(s: String): Color = fromHex(Integer.parseInt(s.stripPrefix("#"), 16))
  /** An entry of FLTK's 256-color map. */
  def byIndex(i: Int): Color = Color(i & 0xff)
  /** One of FLTK's 24 grays (0 = black .. 23 = white). */
  def grayRamp(i: Int): Color = Color(32 + math.max(0, math.min(23, i)))
  /** Changes a colormap entry (affects everything drawn with that index). */
  def setIndex(i: Int, r: Int, g: Int, b: Int): Unit =
    fl.Fl_set_color(i.toUInt, r.toUByte, g.toUByte, b.toUByte)
  /** A blend: `weight` of `a`, the rest of `b`. */
  def average(a: Color, b: Color, weight: Double): Color =
    val (ar, ag, ab) = a.toRgb
    val (br, bg, bb) = b.toRgb
    def mix(x: Int, y: Int) = (x * weight + y * (1 - weight)).round.toInt
    rgb(mix(ar, br), mix(ag, bg), mix(ab, bb))
  extension (c: Color)
    /** (r, g, b) of this color, looking indexed colors up in the colormap. */
    def toRgb: (Int, Int, Int) =
      Zone {
        val a = alloc[CUnsignedChar](3)
        fl.Fl_get_color_rgb(c.code.toUInt, a, a + 1, a + 2)
        (a(0).toInt, a(1).toInt, a(2).toInt)
      }
    def toHexString: String = { val (r, g, b) = c.toRgb; f"#$r%02x$g%02x$b%02x" }
    def darker: Color   = Color(fl.Fl_darker(c.code.toUInt).toInt)
    def lighter: Color  = Color(fl.Fl_lighter(c.code.toUInt).toInt)
    def inactive: Color = Color(fl.Fl_inactive(c.code.toUInt).toInt)
    /** `c`, or black/white if `c` wouldn't be readable on `background`. */
    def contrast(background: Color): Color = Color(fl.Fl_contrast(c.code.toUInt, background.code.toUInt).toInt)
    /** True for 0xRRGGBB00 colors, false for colormap indexes. */
    def isRgb: Boolean = (c.code & 0xffffff00) != 0

trait FontExtras:
  /** Font `i` (0-15 built in; more after `Font.loadSystemFonts()`). */
  def byIndex(i: Int): Font = Font(i)
  // How far FLTK's font table can be read. Until fonts are loaded it is a
  // static array of 16, and `Fl::get_font(i)` doesn't check bounds
  // (Fl_Quartz_Graphics_Driver_font.cxx, `font_name(int)`), so looking for
  // the end by reading until a null name read past the array.
  private var readable = 16
  private[fltk] def tableHolds(n: Int): Unit = readable = readable max n

  /** Loads the system's fonts into FLTK's table; returns how many fonts there are. */
  def loadSystemFonts(): Int = App.setFonts()
  /** Number of fonts in FLTK's table: 16 until `loadSystemFonts()`. */
  def count: Int = { App.checkThread(); (0 until readable).takeWhile(i => fl.Fl_get_font(i) != null).size }
  /** Names of all fonts in FLTK's table, by index. */
  def all: IndexedSeq[String] = { App.checkThread(); (0 until count).map(i => fromCString(fl.Fl_get_font_name(i))) }
  /** The font with that name (as in `all`), if loaded. */
  def byName(name: String): Option[Font] = all.indexOf(name) match
    case -1 => None
    case i  => Some(Font(i))
  /** Replaces font `slot` with a system font by name (e.g. "Menlo"). FLTK
    * keeps the name's pointer (`Fl::set_font` doesn't copy it), so a C copy
    * is made and kept for good.
    */
  def set(slot: Font, name: String): Unit =
    App.checkThread()
    fl.Fl_set_font2(slot.code, mallocCString(name))
    tableHolds(slot.code + 1) // FLTK grows the table to hold the slot
  extension (f: Font)
    /** FLTK's name for it. */
    def fontName: String = { App.checkThread(); val n = fl.Fl_get_font_name(f.code); if n == null then "" else fromCString(n) }
    /** FLTK's readable name, and whether the font is bold and italic
      * (`Fl::get_font_name(f, &attributes)`). Each platform decides: on macOS
      * from "Bold", "Italic" or "Oblique" in the font's name
      * (`src/drivers/Quartz/Fl_Quartz_Graphics_Driver_font.cxx:148-162`).
      */
    def fontNameAndStyle: (String, Boolean, Boolean) =
      App.checkThread()
      Zone {
        val attrs = alloc[CInt](1)
        val n     = fl.Fl_get_font_name2(f.code, attrs)
        (if n == null then "" else fromCString(n), (!attrs & 1) != 0, (!attrs & 2) != 0) // FL_BOLD, FL_ITALIC
      }

trait EventExtras

trait KeyExtras:
  /** The key that types `c` (FLTK uses ASCII/Unicode codes for those). */
  def fromChar(c: Char): Key = Key(c.toInt)
  /** Function key F`n`. */
  def F(n: Int): Key = Key(0xffbd + n)
  extension (k: Key)
    /** The character, for printable keys. */
    def toChar: Option[Char] = if k.code >= 32 && k.code < 0xff00 then Some(k.code.toChar) else None
    def isFunctionKey: Boolean = k.code > 0xffbd && k.code <= 0xffbd + 35

trait ShortcutExtras:
  // `Shortcut('s')` and `Shortcut.Ctrl | 's'` are generated in enums.scala
  // (overload resolution needs them next to the Int versions).
  def key(k: Key): Shortcut = Shortcut(k.code)
  /** The platform's command modifier, FLTK's `FL_COMMAND`: Cmd (`Meta`) on macOS, `Ctrl`
    * elsewhere (`Fl_Darwin_System_Driver.cxx`, `Fl_System_Driver.cxx`). Use it for the usual
    * shortcuts: `Shortcut.Command | 's'` is Cmd-S on a Mac and Ctrl-S elsewhere.
    */
  def Command: Shortcut = if scala.scalanative.meta.LinktimeInfo.isMac then Shortcut.Meta else Shortcut.Ctrl
  /** The other one, FLTK's `FL_CONTROL`: `Ctrl` on macOS, `Meta` elsewhere. */
  def Control: Shortcut = if scala.scalanative.meta.LinktimeInfo.isMac then Shortcut.Ctrl else Shortcut.Meta
  extension (s: Shortcut)
    /** `Shortcut.Ctrl + Key.F1`. (Not `|`: inside enums.scala Key and Shortcut
      * are both Int, so that overload would clash with Shortcut's own `|`.) */
    def +(k: Key): Shortcut = Shortcut(s.code | k.code)

/** FLTK 1.4's `Fl_Callback_Reason` (`Enumerations.H`); cfltk has no enum for it.
  * Values come straight from FLTK. An opaque Int, so unknown values pass through. */
opaque type CallbackReason = Int
object CallbackReason:
  inline def apply(code: Int): CallbackReason = code
  val Unknown: CallbackReason     = 0
  val Selected: CallbackReason    = 1
  val Deselected: CallbackReason  = 2
  val Reselected: CallbackReason  = 3
  val Opened: CallbackReason      = 4
  val Closed: CallbackReason      = 5
  val Dragged: CallbackReason     = 6
  val Cancelled: CallbackReason   = 7
  val Changed: CallbackReason     = 8
  val GotFocus: CallbackReason    = 9
  val LostFocus: CallbackReason   = 10
  val Released: CallbackReason    = 11
  val EnterKey: CallbackReason    = 12
  val User: CallbackReason        = 32
  private val names = Vector("Unknown", "Selected", "Deselected", "Reselected", "Opened", "Closed",
    "Dragged", "Cancelled", "Changed", "GotFocus", "LostFocus", "Released", "EnterKey")
  extension (v: CallbackReason)
    inline def code: Int = v
    def name: String =
      if v >= 0 && v < names.size then names(v) else if v >= 32 then s"User+${v - 32}" else s"CallbackReason($v)"
