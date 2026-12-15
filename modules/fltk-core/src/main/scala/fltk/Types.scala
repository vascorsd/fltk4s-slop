package fltk

import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

// Idiomatic versions of FLTK's enums (FL/Enumerations.H).

/** A colour: either an index into FLTK's colour map, or 0xRRGGBB00 RGB. */
opaque type Color = Int
object Color:
  def rgb(r: Int, g: Int, b: Int): Color = ((r & 0xff) << 24) | ((g & 0xff) << 16) | ((b & 0xff) << 8)
  def indexed(i: Int): Color             = i & 0xff

  val Foreground: Color = 0
  val Background: Color = 49
  val Selection: Color  = 15
  val Black: Color      = 56
  val Red: Color        = 88
  val Green: Color      = 63
  val Yellow: Color     = 95
  val Blue: Color       = 216
  val Magenta: Color    = 248
  val Cyan: Color       = 223
  val DarkRed: Color    = 72
  val White: Color      = 255

  private[fltk] def fromC(c: CUnsignedInt): Color = c.toInt
  extension (c: Color) private[fltk] def toC: CUnsignedInt = c.toUInt

/** Built-in fonts; `ordinal` is FLTK's font id. */
enum Font:
  case Helvetica, HelveticaBold, HelveticaItalic, HelveticaBoldItalic
  case Courier, CourierBold, CourierItalic, CourierBoldItalic
  case Times, TimesBold, TimesItalic, TimesBoldItalic
  case Symbol, Screen, ScreenBold, Zapfdingbats

object Font:
  private[fltk] def fromC(i: Int): Font = if i >= 0 && i < values.length then fromOrdinal(i) else Helvetica

/** How a widget's background/border is drawn. */
enum BoxType(private[fltk] val code: Int):
  case NoBox           extends BoxType(0)
  case FlatBox         extends BoxType(1)
  case UpBox           extends BoxType(2)
  case DownBox         extends BoxType(3)
  case UpFrame         extends BoxType(4)
  case DownFrame       extends BoxType(5)
  case ThinUpBox       extends BoxType(6)
  case ThinDownBox     extends BoxType(7)
  case ThinUpFrame     extends BoxType(8)
  case ThinDownFrame   extends BoxType(9)
  case EngravedBox     extends BoxType(10)
  case EmbossedBox     extends BoxType(11)
  case EngravedFrame   extends BoxType(12)
  case EmbossedFrame   extends BoxType(13)
  case BorderBox       extends BoxType(14)
  case BorderFrame     extends BoxType(16)

object BoxType:
  private[fltk] def fromC(i: Int): BoxType = values.find(_.code == i).getOrElse(NoBox)

/** Where a label is drawn relative to its widget. Combine with `|`. */
opaque type Align = Int
object Align:
  val Center: Align = 0x0000
  val Top: Align    = 0x0001
  val Bottom: Align = 0x0002
  val Left: Align   = 0x0004
  val Right: Align  = 0x0008
  val Inside: Align = 0x0010
  val Clip: Align   = 0x0040
  val Wrap: Align   = 0x0080
  extension (a: Align)
    def |(b: Align): Align       = a | b
    private[fltk] def toC: CInt  = a
  private[fltk] def fromC(i: Int): Align = i

/** When a widget calls its callback (FLTK's `Fl_When`). */
enum When(private[fltk] val code: Int):
  case Never           extends When(0)
  case Changed         extends When(1)  // on every change (e.g. each keystroke)
  case NotChanged      extends When(2)  // on every interaction
  case Release         extends When(4)  // mouse/key released and value changed
  case ReleaseAlways   extends When(6)
  case EnterKey        extends When(8)  // Enter pressed and value changed
  case EnterKeyAlways  extends When(10)
  case EnterKeyChanged extends When(11)

object When:
  private[fltk] def fromC(i: Int): When = values.find(_.code == i).getOrElse(Release)

/** Low-level events a widget receives (FLTK's `Fl_Event`). */
enum Event:
  case NoEvent, Push, Release, Enter, Leave, Drag, Focus, Unfocus, KeyDown, KeyUp
  case Close, Move, Shortcut, Deactivate, Activate, Hide, Show, Paste, SelectionClear
  case MouseWheel, DndEnter, DndDrag, DndLeave, DndRelease, ScreenConfigurationChanged
  case Fullscreen, ZoomGesture, ZoomEvent
  case Other(code: Int)

object Event:
  private val known = Array(
    NoEvent, Push, Release, Enter, Leave, Drag, Focus, Unfocus, KeyDown, KeyUp, Close, Move,
    Shortcut, Deactivate, Activate, Hide, Show, Paste, SelectionClear, MouseWheel, DndEnter,
    DndDrag, DndLeave, DndRelease, ScreenConfigurationChanged, Fullscreen, ZoomGesture, ZoomEvent
  )
  private[fltk] def fromC(i: Int): Event = if i >= 0 && i < known.length then known(i) else Other(i)

/** A snapshot of FLTK's global "current event" state. FLTK only keeps it
  * valid while the event is being handled, so it's copied out immediately.
  *
  * @param key    FLTK key code (ASCII for printable keys) for key events
  * @param text   text typed by a key event ("" otherwise)
  * @param button mouse button (1 left, 2 middle, 3 right) for mouse events
  */
final case class EventInfo(
    event: Event,
    x: Int,
    y: Int,
    button: Int,
    clicks: Int,
    key: Int,
    text: String,
    dx: Int,
    dy: Int
)

enum Scheme(private[fltk] val name: String):
  case Base    extends Scheme("base")
  case Gtk     extends Scheme("gtk+")
  case Gleam   extends Scheme("gleam")
  case Plastic extends Scheme("plastic")
  case Oxy     extends Scheme("oxy")
