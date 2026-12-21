package fltk

import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.ops.{Raw, WidgetOps}
import fltk.sys.{fl, Fl_Widget, Fl_Widget_Tracker}

final class WidgetDeletedException(what: String) extends IllegalStateException(s"$what was already deleted")

/** A safe handle to a C++ FLTK widget: the Scala version of the Rust fltk
  * crate's `WidgetExt`. Synchronous and mutable like FLTK itself.
  *
  * Every call checks it runs on the GUI thread and that the C++ widget still
  * exists, so mistakes are exceptions instead of crashes.
  *
  * Two kinds of handles:
  *  - widgets created from Scala (`Button(...)`): cfltk's `Widget_Derived<T>`
  *    objects. We get told when they are deleted (by anyone), and they
  *    support `handle`, `draw` and `resizeCallback` hooks.
  *  - widgets FLTK created itself (a Scroll's scrollbars, ...), reached through
  *    `parent`, `children`, `Widget.fromRaw`: tracked with FLTK's
  *    `Fl_Widget_Tracker`; they don't support those hooks (cfltk would treat
  *    the object as a type it isn't).
  *
  * Ownership follows FLTK: a widget belongs to its parent group, and deleting
  * a group deletes its children. A widget is added to the "current group" when
  * created: groups and windows become current when created, until `end()`.
  */
abstract class Widget private[fltk] (private[fltk] val ptr0: Raw, private[fltk] val ops: WidgetOps, created: Boolean):
  App.checkThread()
  private var gone                                   = false
  private var tracker: Ptr[Fl_Widget_Tracker]        = null
  private var callback: (() => Unit) | Null          = null
  private var handler: (Event => Boolean) | Null     = null
  private var drawer: (() => Unit) | Null            = null
  private var resizer: ((Int, Int, Int, Int) => Unit) | Null = null
  private var deleteListeners: List[() => Unit]      = Nil

  if created then
    Registry.addOwn(this, ptr0)
    ops.set_deletion_callback(ptr0, Callbacks.onDeleted, null)
  else
    tracker = fl.Fl_Widget_Tracker_new(ptr0.asInstanceOf[Ptr[Fl_Widget]])
    Registry.addForeign(this, ptr0)

  /** False for widgets FLTK created itself (see the class comment). */
  final val isDerived: Boolean = created

  /** True once the C++ widget is gone (or `delete` was called). */
  final def isDeleted: Boolean =
    if !gone && tracker != null && fl.Fl_Widget_Tracker_deleted(tracker) != 0 then markDeleted()
    gone

  private[fltk] final def check(): Unit =
    App.checkThread()
    if isDeleted then throw WidgetDeletedException(toString)

  private def checkDerived(what: String): Unit =
    check()
    if !isDerived then
      throw UnsupportedOperationException(s"$what needs a widget created from Scala; $this was created by FLTK")

  /** The C++ pointer, for calling `fltk.sys` directly. */
  final def raw: Raw = { check(); ptr0 }
  /** The C++ pointer typed as `Fl_Widget*`. */
  final def widgetPtr: Ptr[Fl_Widget] = raw.asInstanceOf[Ptr[Fl_Widget]]
  protected final def p: Raw = { check(); ptr0 }

  /** Identity. There is one handle per C++ widget (every lookup goes through
    * the registry), so this is "the same widget". Comparing addresses instead
    * made a deleted widget's handle equal to a new widget malloc put at the
    * same address (regress/handle_address_reuse).
    */
  override def equals(o: Any): Boolean = o.asInstanceOf[AnyRef] eq this
  override def hashCode: Int = ptr0.toLong.hashCode
  override def toString: String =
    s"${getClass.getSimpleName}@${java.lang.Long.toHexString(ptr0.toLong)}" + (if gone then " (deleted)" else "")

  // --- geometry ----------------------------------------------------------------
  final def x: Int      = ops.x(p)
  final def y: Int      = ops.y(p)
  final def width: Int  = ops.width(p)
  final def height: Int = ops.height(p)
  final def w: Int      = width
  final def h: Int      = height

  /** Moves/resizes the widget (a group also moves/resizes its children). */
  def resize(x: Int, y: Int, w: Int, h: Int): Unit = ops.resize(p, x, y, w, h)
  /** Resizes only this widget, not a group's children. */
  final def widgetResize(x: Int, y: Int, w: Int, h: Int): Unit = ops.widget_resize(p, x, y, w, h)
  final def setPos(x: Int, y: Int): Unit   = resize(x, y, w, h)
  final def setSize(w: Int, h: Int): Unit  = resize(x, y, w, h)

  // Builder-style helpers, as in Rust (`Frame::default().with_size(200, 100).center_of(&win)`).
  final def withPos(x: Int, y: Int): this.type = { resize(x, y, w, h); this }
  final def withSize(width: Int, height: Int): this.type =
    // A zero-sized group's children would all be scaled to 0: resize just it.
    if w == 0 || h == 0 then widgetResize(x, y, width, height) else resize(x, y, width, height)
    this
  final def withLabel(s: String): this.type    = { label = s; this }
  final def withAlign(a: Align): this.type     = { align = a; this }
  /** Sets FLTK's `type()` (widget-specific: ButtonType, FlexType, ...). */
  final def withType(code: Int): this.type     = { typeCode = code; this }
  final def belowOf(o: Widget, padding: Int = 0): this.type = { resize(o.x, o.y + o.h + padding, w, h); this }
  final def aboveOf(o: Widget, padding: Int = 0): this.type = { resize(o.x, o.y - padding - h, w, h); this }
  final def rightOf(o: Widget, padding: Int = 0): this.type = { resize(o.x + o.w + padding, o.y, w, h); this }
  final def leftOf(o: Widget, padding: Int = 0): this.type  = { resize(o.x - w - padding, o.y, w, h); this }
  /** Centers on `o`. A window's children use window coordinates, so a window
    * counts as being at (0, 0).
    */
  final def centerOf(o: Widget): this.type =
    val (ox, oy) = origin(o)
    resize(ox + (o.w - w) / 2, oy + (o.h - h) / 2, w, h); redraw(); this
  final def centerX(o: Widget): this.type = { resize(origin(o)._1 + (o.w - w) / 2, y, w, h); redraw(); this }
  final def centerY(o: Widget): this.type = { resize(x, origin(o)._2 + (o.h - h) / 2, w, h); redraw(); this }
  final def centerOfParent(): this.type   = { parent.foreach(centerOf); this }
  final def sizeOf(o: Widget): this.type  = { resize(x, y, o.w, o.h); this }
  final def sizeOfParent(): this.type     = { parent.foreach(sizeOf); this }
  private def origin(o: Widget) = if o.isWindow then (0, 0) else (o.x, o.y)

  // --- label & looks -----------------------------------------------------------
  /** The label. Setting it copies the string (FLTK's `copy_label`). */
  final def label: String = str(ops.label(p))
  final def label_=(s: String): Unit = { val q = p; Zone(ops.set_label(q, toCString(s))) }
  /** Size the label needs, as (width, height). */
  final def measureLabel: (Int, Int) =
    val q = p
    Zone { val a = alloc[CInt](2); ops.measure_label(q, a, a + 1); (a(0), a(1)) }
  final def labelSize: Int                 = ops.label_size(p)
  final def labelSize_=(px: Int): Unit     = ops.set_label_size(p, px)
  final def labelColor: Color              = Color(ops.label_color(p).toInt)
  final def labelColor_=(c: Color): Unit   = ops.set_label_color(p, c.code.toUInt)
  final def labelFont: Font                = Font(ops.label_font(p))
  final def labelFont_=(f: Font): Unit     = ops.set_label_font(p, f.code)
  final def labelType: LabelType           = LabelType(ops.label_type(p))
  final def labelType_=(t: LabelType): Unit = ops.set_label_type(p, t.code)
  final def redrawLabel(): Unit            = ops.redraw_label(p)
  final def align: Align                   = Align(ops.align(p))
  final def align_=(a: Align): Unit        = ops.set_align(p, a.code)
  /** The box (background/border) style. FLTK's `box()`, Rust's `frame()`. */
  final def box: BoxType                   = BoxType(ops.box(p))
  final def box_=(b: BoxType): Unit        = ops.set_box(p, b.code)
  final def color: Color                   = Color(ops.color(p).toInt)
  final def color_=(c: Color): Unit        = ops.set_color(p, c.code.toUInt)
  final def selectionColor: Color          = Color(ops.selection_color(p).toInt)
  final def selectionColor_=(c: Color): Unit = ops.set_selection_color(p, c.code.toUInt)
  final def tooltip: String                = str(ops.tooltip(p))
  final def tooltip_=(s: String): Unit     = { val q = p; Zone(ops.set_tooltip(q, toCString(s))) }
  /** FLTK's widget-specific `type()` value. */
  final def typeCode: Int                  = ops.get_type(p)
  final def typeCode_=(t: Int): Unit       = ops.set_type(p, t)

  /** The image drawn with the label, if any (a copy owned by the widget). */
  final def image: Option[Image] = Image.borrowed(ops.image(p))
  /** Sets the image drawn with the label. FLTK keeps its own copy, so `img`
    * can be closed afterwards. `None` removes it.
    */
  final def image_=(img: Option[Image]): Unit = ops.set_image(p, img.fold(null)(_.raw.asInstanceOf[Ptr[Byte]]))
  /** Sets `img`, drawn at the widget's size. The widget's copy is scaled,
    * not `img`. Scaling first would make cfltk's copy resample the pixels
    * down to the drawing size (`copy()` is `copy(w(), h())`), losing HiDPI
    * detail.
    */
  final def setImageScaled(img: Image): Unit =
    image = Some(img)
    image.foreach(_.scale(w, h, proportional = false, canExpand = true))
  final def deimage: Option[Image]            = Image.borrowed(ops.deimage(p))
  final def deimage_=(img: Option[Image]): Unit = ops.set_deimage(p, img.fold(null)(_.raw.asInstanceOf[Ptr[Byte]]))

  // --- state -------------------------------------------------------------------
  /** Shows the widget (a window: puts it on screen).
    *
    * Showing a window for the first time makes FLTK set the current group to
    * none (macOS `makeWindow`, Fl_cocoa.mm:3088), so `show()` inside
    * `group.within { ... }` left the widgets created after it without a
    * parent (FINDINGS 8.8). The current group is put back, unless it was
    * this window or inside it (FLTK's fix for a missing `end()`).
    */
  final def show(): Unit =
    val q   = p
    val cur = fltk.sys.group.Fl_Group_current()
    ops.show(q)
    if cur != null && fltk.sys.group.Fl_Group_current() == null &&
      fltk.sys.widget.Fl_Widget_inside(cur.asInstanceOf[Ptr[Fl_Widget]], q.asInstanceOf[Ptr[Byte]]) == 0
    then fltk.sys.group.Fl_Group_set_current(cur)
  final def hide(): Unit = { ops.hide(p); App.wakeIfNoWindows() }
  /** Visible itself (its parents may still be hidden, see [[visibleR]]). */
  final def visible: Boolean  = ops.visible(p) != 0
  final def visibleR: Boolean = ops.visible_r(p) != 0
  final def active: Boolean   = ops.active(p) != 0.toUInt
  final def activeR: Boolean  = ops.active_r(p) != 0
  final def active_=(on: Boolean): Unit = if on then ops.activate(p) else ops.deactivate(p)
  final def activate(): Unit   = ops.activate(p)
  final def deactivate(): Unit = ops.deactivate(p)
  final def changed: Boolean   = ops.changed(p) != 0
  final def setChanged(): Unit = ops.set_changed(p)
  final def clearChanged(): Unit = ops.clear_changed(p)
  final def redraw(): Unit     = ops.redraw(p)
  /** When the callback runs (FLTK's `when()`, Rust's `trigger()`). */
  final def when: CallbackTrigger             = CallbackTrigger(ops.when(p))
  final def when_=(t: CallbackTrigger): Unit  = ops.set_when(p, t.code)
  final def takesEvents: Boolean = ops.takes_events(p) != 0
  /** Gives it the keyboard focus. False if it doesn't take focus. */
  final def takeFocus(): Boolean = ops.take_focus(p) != 0
  final def hasFocus: Boolean    = fl.Fl_focus() == ptr0.asInstanceOf[Ptr[Fl_Widget]] && !isDeleted
  final def visibleFocus: Boolean = ops.has_visible_focus(p) != 0.toUInt
  final def visibleFocus_=(on: Boolean): Unit = ops.visible_focus(p, if on then 1 else 0)
  final def damage: Damage                     = Damage(ops.damage(p).toInt)
  final def damage_=(d: Damage): Unit          = ops.set_damage(p, d.code.toUByte)
  final def setDamageArea(d: Damage, x: Int, y: Int, w: Int, h: Int): Unit = ops.set_damage_area(p, d.code.toUByte, x, y, w, h)
  final def clearDamage(): Unit                = ops.clear_damage(p)
  /** True if this widget is `o` or inside it (a descendant of `o`). */
  final def inside(o: Widget): Boolean = ops.inside(p, o.raw.asInstanceOf[Ptr[Byte]]) != 0

  // --- tree --------------------------------------------------------------------
  /** The parent group, if it's one we can treat as a group. Some C++ groups
    * aren't (`Tree` holds item widgets but has no group API in cfltk, as
    * in Rust): see [[parentWidget]].
    */
  final def parent: Option[GroupExt]       = Widget.fromRawGroup(ops.parent(p))
  /** The C++ parent, whatever its type. */
  final def parentWidget: Option[Widget]   = Widget.fromRaw(ops.parent(p).asInstanceOf[Raw])
  /** The window this widget is in (not itself). */
  final def window: Option[WindowExt]      = Widget.fromRawWindow(ops.window(p))
  final def topWindow: Option[WindowExt]   = Widget.fromRawWindow(ops.top_window(p))
  final def isWindow: Boolean              = ops.as_window(p) != null
  final def isGroup: Boolean               = ops.as_group(p) != null
  final def asWindow: Option[WindowExt]    = Widget.fromRawWindow(ops.as_window(p))
  final def asGroup: Option[GroupExt]      = Widget.fromRawGroup(ops.as_group(p))

  // --- callbacks & hooks (see the `fltk` package's extension methods) -----------
  private[fltk] final def setCallbackFn(f: () => Unit): Unit =
    val q = p
    if callback == null then ops.set_callback(q, Callbacks.onCallback, null)
    callback = f
  /** Runs the callback as if the user did it (FLTK's `do_callback`). */
  final def doCallback(): Unit = ops.do_callback(p)

  private[fltk] final def setHandleFn(f: Event => Boolean): Unit =
    checkDerived("handle")
    if handler == null then ops.handle(ptr0, Callbacks.onHandle, null)
    handler = f
  /** Removes the `handle` hook: events go to the widget's own handling only. */
  final def clearHandle(): Unit =
    checkDerived("handle")
    ops.handle(ptr0, null, null); handler = null
  /** Sends `e` to the widget as if FLTK dispatched it. */
  final def handleEvent(e: Event): Boolean = ops.handle_event(p, e.code) != 0

  private[fltk] final def setDrawFn(f: () => Unit, superDraw: Boolean, superFirst: Boolean): Unit =
    checkDerived("draw")
    ops.super_draw(widgetPtr, if superDraw then 1 else 0)
    ops.super_draw_first(widgetPtr, if superFirst then 1 else 0)
    if drawer == null then ops.draw(ptr0, Callbacks.onDraw, null)
    drawer = f
  /** Whether FLTK's own `handle` runs before (default) or after the `handle` hook. */
  final def superHandleFirst(on: Boolean): Unit = { checkDerived("superHandleFirst"); ops.super_handle_first(widgetPtr, if on then 1 else 0) }

  private[fltk] final def setResizeFn(f: (Int, Int, Int, Int) => Unit): Unit =
    checkDerived("resizeCallback")
    if resizer == null then ops.resize_callback(ptr0, Callbacks.onResize, null)
    resizer = f

  /** Runs when the C++ widget is deleted (directly, with its parent, or by
    * FLTK). The widget can no longer be used at that point.
    */
  final def onDelete(f: () => Unit): Unit = { check(); deleteListeners ::= f }

  private[fltk] final def fireCallback(): Unit  = if !gone then { val f = callback; if f != null then f() }
  private[fltk] final def fireHandle(e: Event): Boolean = !gone && { val f = handler; f != null && f(e) }
  private[fltk] final def fireDraw(): Unit      = if !gone then { val f = drawer; if f != null then f() }
  private[fltk] final def fireResize(x: Int, y: Int, w: Int, h: Int): Unit =
    if !gone then { val f = resizer; if f != null then f(x, y, w, h) }

  // --- lifecycle ---------------------------------------------------------------

  /** Deletes the C++ widget and its children. Using it afterwards throws.
    * Inside a callback FLTK deletes it at the next event-loop turn (its rule
    * for deleting widgets in callbacks; a dialog or `App.check()` later in the
    * same callback is one, FINDINGS 13), but this handle is dead right away.
    */
  final def delete(): Unit =
    check()
    // A parent deleted earlier in this callback (deferred) takes its children
    // with it: deleting the child too would free it twice (FLTK: delete only
    // the top group). Its handle just dies now (FINDINGS 8.10).
    if parent.exists(_.isDeleted) then { markDeleted(); return }
    parent.foreach(_.remove(this))
    val q = ptr0
    if Callbacks.depth > 0 || !isDerived then
      markDeleted()
      // Fl::delete_widget only queues it: the event loop deletes it later
      if ops eq fltk.ops.Fl_Sys_Menu_Bar then SysMenuBar.deletionQueued(q)
      fl.Fl_delete_widget(q.asInstanceOf[Ptr[Fl_Widget]])
    else ops.delete(q) // our deletion callback marks it
    App.wakeIfNoWindows()

  /** The C++ object is gone or going: forget it, notify listeners. */
  private[fltk] final def markDeleted(): Unit =
    if !gone then
      gone = true
      callback = null; handler = null; drawer = null; resizer = null
      if tracker != null then { fl.Fl_Widget_Tracker_delete(tracker); tracker = null }
      val ls = deleteListeners
      deleteListeners = Nil
      ls.reverse.foreach(f => Callbacks.guard(())(f()))

  protected final def str(c: CString): String = if c == null then "" else fromCString(c)

object Widget:
  /** The handle for a C++ widget pointer: the existing one, or a new handle of
    * the right family for widgets FLTK created itself. None for null.
    */
  def fromRaw(r: Raw | Ptr[Byte] | Ptr[Fl_Widget]): Option[Widget] =
    val q = r.asInstanceOf[Raw]
    if q == null then None else Registry.get(q).orElse(Some(Foreign.wrap(q)))

  /** Diagnostics: widgets created from Scala whose C++ object still exists.
    * Goes back down when FLTK deletes them (directly, or with their parent).
    */
  def liveCount: Int = Registry.liveCount

  private[fltk] def fromRawGroup(r: Ptr[Byte]): Option[GroupExt] =
    fromRaw(r).collect { case g: GroupExt => g }
  private[fltk] def fromRawWindow(r: Ptr[Byte]): Option[WindowExt] =
    fromRaw(r).collect { case w: WindowExt => w }

  /** Creates a widget the way FLTK/Rust do: `X_new` adds it to the current
    * group. The label is set afterwards because `X_new` keeps the C string
    * pointer instead of copying it.
    */
  private[fltk] def create[W <: Widget](ops: WidgetOps, wrap: Raw => W)(x: Int, y: Int, w: Int, h: Int, label: String): W =
    App.checkThread()
    val wd = wrap(ops.`new`(x, y, w, h, null))
    if label.nonEmpty then wd.label = label
    wd

  // Hooks typed with the widget's own type. Here in the companion, they are
  // in implicit scope for every widget: no import needed.
  extension [W <: Widget](w: W)
    /** Sets the widget's main action (button pressed, input edited, window
      * close requested...). Runs on the GUI thread: keep it short, the UI is
      * frozen while it runs. Replaces the previous one.
      */
    def setCallback(f: W => Unit): Unit = w.setCallbackFn(() => f(w))
    /** Sees every low-level event the widget gets, after the widget's own
      * handling (unless `superHandleFirst(false)`). Return true if you used it:
      * FLTK only sends some events (drag, release, keys) to widgets that
      * returned true for the event before (push, focus).
      */
    def handle(f: (W, Event) => Boolean): Unit = w.setHandleFn(e => f(w, e))
    /** Custom drawing with `fltk.Draw`, after FLTK's own drawing of the widget
      * (or instead of it if `superDraw = false`).
      */
    def draw(f: W => Unit, superDraw: Boolean = true, superFirst: Boolean = true): Unit =
      w.setDrawFn(() => f(w), superDraw, superFirst)
    /** Runs after the widget is moved or resized. */
    def resizeCallback(f: (W, Int, Int, Int, Int) => Unit): Unit = w.setResizeFn((x, y, ww, hh) => f(w, x, y, ww, hh))

/** Companion helper for concrete widget types: `Button(x, y, w, h, "label")`
  * and `Button()` (zero-sized, for the builder helpers), like Rust's
  * `Button::new` and `Button::default`.
  */
abstract class WidgetCompanion[W <: Widget](ops: WidgetOps, wrap: Raw => W):
  def apply(x: Int, y: Int, w: Int, h: Int, label: String = ""): W = Widget.create(ops, wrap)(x, y, w, h, label)
  def apply(): W = apply(0, 0, 0, 0)
  /** Wraps a pointer to a C++ widget known to be of this type. Prefer
    * [[Widget.fromRaw]], which checks the type.
    */
  def unsafeFromRaw(r: Raw): W = Registry.get(r).map(_.asInstanceOf[W]).getOrElse(wrap(r))
