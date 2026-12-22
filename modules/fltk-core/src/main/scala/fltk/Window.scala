package fltk

import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.ops.{Raw, WidgetOps, WindowOps}
import fltk.sys.{fl, window as sysWindow}

/** Top-level (or sub-) windows (Rust's `WindowExt`). A window is a group:
  * creating one makes it the current group until `end()`.
  *
  * Closing a window (close button, Esc) runs its callback; without one, FLTK
  * hides it. The event loop ([[App.run]]) ends when no window is shown.
  */
trait WindowExt extends GroupExt:
  private[fltk] def windowOps: WindowOps

  final def shown: Boolean = windowOps.shown(p) != 0
  /** Lets the OS choose the position (until moved). */
  final def freePosition(): Unit = windowOps.free_position(p)
  /** Centers the window on the screen it's on. */
  final def centerScreen(): Unit =
    val (sx, sy, sw, sh) = Screen.workArea(Screen.num(x, y))
    resize(sx + (sw - w) / 2, sy + (sh - h) / 2, w, h)
  /** Modal: blocks the other windows while shown. */
  final def makeModal(on: Boolean): Unit = windowOps.make_modal(p, (if on then 1 else 0).toUInt)
  final def clearModalStates(): Unit     = windowOps.clear_modal_states(p)
  final def fullscreen(on: Boolean): Unit = windowOps.fullscreen(p, (if on then 1 else 0).toUInt)
  final def fullscreenActive: Boolean    = windowOps.fullscreen_active(p) != 0.toUInt
  final def iconize(): Unit              = windowOps.iconize(p)
  final def maximize(): Unit             = windowOps.maximize(p)
  final def unMaximize(): Unit           = windowOps.un_maximize(p)
  final def maximizeActive: Boolean      = windowOps.maximize_active(p) != 0.toUInt
  /** Draws into this window from outside `draw` (for immediate-mode drawing). */
  final def makeCurrent(): Unit          = windowOps.make_current(p)
  final def border: Boolean              = windowOps.border(p) != 0
  final def border_=(on: Boolean): Unit  = windowOps.set_border(p, if on then 1 else 0)
  /** Min/max size the user can resize to (max 0 = unlimited). */
  final def sizeRange(minW: Int, minH: Int, maxW: Int = 0, maxH: Int = 0): Unit =
    windowOps.size_range(p, minW, minH, maxW, maxH)
  /** Positions the window so that `w` is under the mouse. */
  final def hotspot(w: Widget): Unit     = windowOps.hotspot(p, w.widgetPtr)
  final def forcePosition(on: Boolean): Unit = windowOps.force_position(p, if on then 1 else 0)
  final def decoratedW: Int              = windowOps.decorated_w(p)
  final def decoratedH: Int              = windowOps.decorated_h(p)
  final def xRoot: Int                   = windowOps.x_root(p)
  final def yRoot: Int                   = windowOps.y_root(p)
  final def screenNum: Int               = windowOps.screen_num(p)
  final def screenNum_=(n: Int): Unit    = windowOps.set_screen_num(p, n)
  /** Waits until the window is really on screen (after `show()`). */
  final def waitForExpose(): Unit        = windowOps.wait_for_expose(p)
  /** Window opacity, 0 (transparent) to 255. */
  final def opacity: Int                 = windowOps.alpha(p).toInt
  final def opacity_=(a: Int): Unit      = windowOps.set_alpha(p, a.toUByte)
  final def setCursor(c: Cursor): Unit   = windowOps.set_cursor(p, c.code) // FLTK has no getter
  final def defaultCursor(c: Cursor): Unit = windowOps.default_cursor(p, c.code)
  /** Uses `img` as mouse cursor, with its hot spot at (hotX, hotY).
    *
    * cfltk casts the image to `Fl_RGB_Image*` (cfl_window.cpp:212-216), so
    * other image types are converted first, as for [[setIcon]]. FLTK copies
    * the pixels (Fl_cocoa.mm:4080), so the converted copy is closed after.
    */
  final def setCursorImage(img: Image, hotX: Int, hotY: Int): Unit =
    val q = p
    img match
      case rgb: RgbImage => windowOps.set_cursor_image(q, rgb.raw.asInstanceOf[Ptr[Byte]], hotX, hotY)
      case other =>
        val rgb = other.toRgb
        try windowOps.set_cursor_image(q, rgb.raw.asInstanceOf[Ptr[Byte]], hotX, hotY)
        finally rgb.close()
  /** Window class name (X11 WM_CLASS, Wayland app id). */
  final def xclass: String               = str(windowOps.xclass(p))
  final def xclass_=(s: String): Unit    = { val q = p; Zone(windowOps.set_xclass(q, toCString(s))) }
  final def iconLabel: String            = str(windowOps.icon_label(p))
  final def iconLabel_=(s: String): Unit = { val q = p; Zone(windowOps.set_icon_label(q, toCString(s))) }
  /** Sets (or with None clears) the window icon. FLTK keeps its own copy.
    *
    * FLTK window icons are RGB images: cfltk casts whatever it gets to
    * `Fl_RGB_Image*`, so other image types are converted first (`toRgb`).
    * There's no getter: cfltk's `icon()` returns FLTK's legacy platform icon
    * data, not an image.
    */
  final def setIcon(img: Option[Image]): Unit =
    val q = p
    img match
      case None                => windowOps.set_icon(q, null)
      case Some(rgb: RgbImage) => windowOps.set_icon(q, rgb.raw.asInstanceOf[Ptr[Byte]])
      case Some(other) =>
        val rgb = other.toRgb
        try windowOps.set_icon(q, rgb.raw.asInstanceOf[Ptr[Byte]])
        finally rgb.close()
  final def setIcon(img: Image): Unit = setIcon(Some(img))
  /** Non-rectangular window: the image's transparent parts are cut out. */
  /** A copy of the window's shape image (yours to close): cfltk returns
    * `shape()->copy()` (cfl_window.cpp).
    */
  final def shape: Option[Image]         = Image.wrap(windowOps.shape(p), owned = true)
  final def shape_=(img: Option[Image]): Unit = { val q = p; Image.unshared(img)(windowOps.set_shape(q, _)) }
  /** Override-redirect (no decorations, not managed: popups, tooltips). */
  final def setOverride(): Unit          = windowOps.set_override(p)
  final def isOverride: Boolean          = windowOps.`override`(p) != 0
  /** The platform window (NSWindow*, HWND, X11 Window...). */
  final def rawHandle: Ptr[Byte]         = windowOps.raw_handle(p)

/** Window constructors: `X(x, y, w, h, title)`, `X(w, h, title)` (placed by
  * the OS) and `X()` (zero-sized and placed by the OS, for the builder
  * helpers), like Rust's `new` and `default`.
  *
  * A window created while a group is current (another window before its
  * `end()`) is added to that group: it becomes a subwindow embedded in it.
  * That holds for `X(x, y, w, h, title)` and `X()`, and is how subwindows are
  * made. `X(w, h, title)` is always top-level, like FLTK's `Fl_Window(w, h)`:
  * it clears the current group first, so a forgotten `end()` can't embed a
  * dialog in another window (docs/FINDINGS.md §13).
  */
abstract class WindowCompanion[W <: WindowExt](ops: WidgetOps, wrap: Raw => W) extends WidgetCompanion[W](ops, wrap):
  def apply(w: Int, h: Int, title: String): W =
    Group.setCurrent(None) // top-level, like Fl_Window(w, h); the new window becomes current
    val win = apply(0, 0, w, h, title)
    win.freePosition()
    win
  override def apply(): W =
    val win = super.apply()
    win.freePosition()
    win
  /** The default WM_CLASS for new windows. */
  def defaultXclass: String = { App.checkThread(); val c = fltk.ops.Fl_Window.default_xclass(); if c == null then "" else fromCString(c) }
  def defaultXclass_=(s: String): Unit = { App.checkThread(); Zone(fltk.ops.Fl_Window.set_default_xclass(toCString(s))) }

/** A double-buffered window, like Rust's `window::Window`. */
type Window = DoubleWindow
val Window: DoubleWindow.type = DoubleWindow

// `<Class>Methods` traits are mixed into the generated classes (tools/bindgen).
trait DoubleWindowMethods:
  self: DoubleWindow =>
  /** Forces the window to be redrawn now. */
  def flush(): Unit = sysWindow.Fl_Double_Window_flush(raw)

trait PlainWindowMethods:
  self: PlainWindow =>
  /** Lets a subwindow be dragged outside its parent window. */
  def allowExpandOutsideParent(): Unit = sysWindow.Fl_Window_allow_expand_outside_parent(raw)

trait OverlayWindowMethods:
  self: OverlayWindow =>
  private var overlayDrawer: (() => Unit) | Null = null

  /** Draws the overlay: FLTK calls `f` (with the drawing functions of
    * [[Draw]]) on top of the window's normal drawing, after [[redrawOverlay]].
    * Replaces any earlier overlay drawing. Like the Rust `draw_overlay`.
    */
  final def drawOverlay(f: => Unit): Unit =
    val q = raw.asInstanceOf[Ptr[fltk.sys.Fl_Overlay_Window]]
    if overlayDrawer == null then sysWindow.Fl_Overlay_Window_draw_overlay(q, OverlayWindowMethods.onDrawOverlay, null)
    overlayDrawer = () => f

  /** Asks FLTK to draw the overlay again (cheap: the window isn't redrawn). */
  final def redrawOverlay(): Unit = sysWindow.Fl_Overlay_Window_redraw_overlay(raw.asInstanceOf[Ptr[fltk.sys.Fl_Overlay_Window]])

  private[fltk] final def fireOverlay(): Unit = { val f = overlayDrawer; if f != null && !isDeleted then f() }

object OverlayWindowMethods:
  // One static C callback; the Scala closure stays on the window's handle
  // (nothing for cfltk's overlay destructor to free: it frees nothing).
  private[fltk] val onDrawOverlay: fltk.sys.custom_draw_callback =
    CFuncPtr2.fromScalaFunction { (w: Ptr[fltk.sys.Fl_Widget], _: Ptr[Byte]) =>
      Callbacks.guard(())(Callbacks.lookup(w).foreach {
        case o: OverlayWindow => o.fireOverlay()
        case _                => ()
      })
    }

object Windows:
  /** All shown windows, subwindows included (FLTK's list of shown windows,
    * `Fl::first_window`/`next_window`, has them; its comments say top-level).
    */
  def all: List[WindowExt] =
    App.checkThread()
    Iterator.iterate(fl.Fl_first_window())(fl.Fl_next_window).takeWhile(_ != null)
      .flatMap(Widget.fromRawWindow).toList
  def first: Option[WindowExt] = { App.checkThread(); Widget.fromRawWindow(fl.Fl_first_window()) }
  /** The window that has a modal grab, if any. */
  def grab: Option[WindowExt] = { App.checkThread(); Widget.fromRawWindow(fl.Fl_grab()) }
  /** The window for a platform window handle. */
  def fromRawHandle(h: Ptr[Byte]): Option[WindowExt] =
    App.checkThread(); Widget.fromRawWindow(sysWindow.Fl_Window_find_by_handle(h).asInstanceOf[Ptr[Byte]])
