package fltk

import scala.collection.mutable
import scala.scalanative.unsafe.*

import fltk.sys.*

final class WidgetDeletedException(what: String) extends IllegalStateException(s"$what was already deleted")

/** Base of all widgets: a safe handle to a C++ FLTK widget.
  *
  * Synchronous and mutable, like the Rust `fltk` crate. Each call checks that
  * it runs on the GUI thread and that the widget still exists, so mistakes
  * are exceptions instead of crashes.
  *
  * Ownership: a widget added to a group (e.g. a window) is owned by it.
  * Deleting the group deletes its children.
  */
sealed abstract class Widget private[fltk] (private[fltk] val ops: WidgetOps, ptr: Raw):
  App.checkThread()
  private[fltk] val id: Long                 = Callbacks.register(this)
  private var deleted                        = false
  private[fltk] var parentGroup: Group | Null = null
  private var callback: (() => Unit) | Null   = null
  private var handler: (Event => Boolean) | Null = null
  private var deleteListeners: List[() => Unit] = Nil

  ops.setCallback(ptr, Callbacks.onCallback, Callbacks.userData(id))
  ops.handle(ptr, Callbacks.onHandle, Callbacks.userData(id))

  private[fltk] final def check(): Unit =
    App.checkThread()
    if deleted then throw WidgetDeletedException(toString)

  /** The underlying C pointer, for calling `fltk.sys` directly. */
  final def raw: Raw = { check(); ptr }
  final def isDeleted: Boolean = deleted

  // --- properties --------------------------------------------------------------
  final def label: String = { check(); str(ops.label(ptr)) }
  final def label_=(s: String): Unit = { check(); Zone(ops.setLabel(ptr, toCString(s))) }

  final def labelSize: Int = { check(); ops.labelSize(ptr) }
  final def labelSize_=(px: Int): Unit = { check(); ops.setLabelSize(ptr, px); ops.redraw(ptr) }

  final def labelColor: Color = { check(); Color.fromC(ops.labelColor(ptr)) }
  final def labelColor_=(c: Color): Unit = { check(); ops.setLabelColor(ptr, c.toC); ops.redraw(ptr) }

  final def labelFont: Font = { check(); Font.fromC(ops.labelFont(ptr)) }
  final def labelFont_=(f: Font): Unit = { check(); ops.setLabelFont(ptr, f.ordinal); ops.redraw(ptr) }

  final def color: Color = { check(); Color.fromC(ops.color(ptr)) }
  final def color_=(c: Color): Unit = { check(); ops.setColor(ptr, c.toC); ops.redraw(ptr) }

  final def box: BoxType = { check(); BoxType.fromC(ops.box(ptr)) }
  final def box_=(b: BoxType): Unit = { check(); ops.setBox(ptr, b.code); ops.redraw(ptr) }

  final def align: Align = { check(); Align.fromC(ops.align(ptr)) }
  final def align_=(a: Align): Unit = { check(); ops.setAlign(ptr, a.toC); ops.redraw(ptr) }

  /** When the callback fires (e.g. `When.Changed` for every keystroke). */
  final def when: When = { check(); When.fromC(ops.when(ptr)) }
  final def when_=(w: When): Unit = { check(); ops.setWhen(ptr, w.code) }

  final def tooltip: String = { check(); str(ops.tooltip(ptr)) }
  final def tooltip_=(s: String): Unit = { check(); Zone(ops.setTooltip(ptr, toCString(s))) }

  final def x: Int      = { check(); ops.x(ptr) }
  final def y: Int      = { check(); ops.y(ptr) }
  final def width: Int  = { check(); ops.width(ptr) }
  final def height: Int = { check(); ops.height(ptr) }
  final def resize(x: Int, y: Int, w: Int, h: Int): Unit = { check(); ops.resize(ptr, x, y, w, h) }

  final def visible: Boolean = { check(); ops.visible(ptr) }
  final def show(): Unit     = { check(); ops.show(ptr) }
  final def hide(): Unit     = { check(); ops.hide(ptr) }

  final def active: Boolean = { check(); ops.active(ptr) }
  final def active_=(on: Boolean): Unit = { check(); if on then ops.activate(ptr) else ops.deactivate(ptr) }

  final def redraw(): Unit = { check(); ops.redraw(ptr) }
  final def parent: Option[Group] = { check(); Option(parentGroup) }

  // --- callbacks ---------------------------------------------------------------

  /** The widget's main action (button pressed, input edited, window close
    * requested, ...). Runs on the GUI thread: keep it short, the UI is frozen
    * while it runs. Replaces the previous one.
    */
  final def setCallback(f: () => Unit): Unit = { check(); callback = f }
  final def clearCallback(): Unit          = { check(); callback = null }
  /** Triggers the callback as if the user did it. */
  final def doCallback(): Unit             = { check(); ops.doCallback(ptr) }

  /** Sees every low-level event (mouse, keys, focus, ...) before the widget
    * does. Return true to consume it, false to let the widget handle it as
    * usual. Use `App.eventInfo()` inside for the details.
    */
  final def handle(f: Event => Boolean): Unit = { check(); handler = f }
  final def clearHandle(): Unit               = { check(); handler = null }

  /** Runs when the widget is deleted (directly or with its parent). */
  final def onDelete(f: () => Unit): Unit = { check(); deleteListeners ::= f }

  /** What happens when no callback is set. */
  protected def defaultCallback(): Unit = ()

  private[fltk] final def fireCallback(): Unit =
    if !deleted then
      val cb = callback
      if cb != null then cb() else defaultCallback()

  private[fltk] final def fireHandle(e: Event): Boolean =
    val h = handler
    !deleted && h != null && h(e)

  // --- lifecycle ---------------------------------------------------------------

  /** Deletes the C++ widget (and its children). Using it afterwards throws. */
  final def delete(): Unit =
    check()
    val p = parentGroup
    if p != null then p.detach(this)
    markDeleted()
    if Callbacks.depth > 0 then
      // We may be inside this widget's (or a child's) own callback: let FLTK
      // delete it once it's safe (FLTK's own rule for deleting in callbacks).
      fltk.sys.fl.Fl_delete_widget(ptr)
    else ops.delete(ptr)
    if p != null && !p.isDeleted then p.redraw()

  /** The C++ object is gone or going: forget it, notify listeners. */
  private[fltk] def markDeleted(): Unit =
    if !deleted then
      deleted = true
      callback = null
      handler = null
      Callbacks.unregister(id)
      val ls = deleteListeners
      deleteListeners = Nil
      ls.reverse.foreach(_())

  override def toString: String =
    s"${getClass.getSimpleName}#$id" + (if deleted then " (deleted)" else "")

  private def str(p: CString): String = if p == null then "" else fromCString(p)

/** A widget containing other widgets. */
sealed abstract class Group private[fltk] (gops: GroupOps, ptr: Raw) extends Widget(gops, ptr):
  private val kids = mutable.LinkedHashSet.empty[Widget]

  final def children: List[Widget] = { check(); kids.toList }

  /** Adds `w` (moving it out of its previous group), and returns it. */
  final def add[W <: Widget](w: W): W =
    check(); w.check()
    val old = w.parentGroup
    if old != null then old.detach(w)
    gops.add(ptr, w.raw)
    kids += w
    w.parentGroup = this
    gops.redraw(ptr)
    w

  /** Removes `w` without deleting it. */
  final def remove(w: Widget): Unit =
    check()
    if kids.contains(w) then { detach(w); gops.redraw(ptr) }

  /** The child that grows/shrinks when this group is resized. */
  final def resizable(w: Widget): Unit = { check(); w.check(); gops.resizable(ptr, w.raw) }

  private[fltk] final def detach(w: Widget): Unit =
    gops.remove(ptr, w.raw)
    kids -= w
    w.parentGroup = null

  override private[fltk] def markDeleted(): Unit =
    if !isDeleted then
      kids.foreach(_.markDeleted()) // C++ deletes children with their group
      kids.clear()
      super.markDeleted()

// --- concrete widgets ------------------------------------------------------------

/** A top-level window. Without a callback, closing it just hides it. */
final class Window private (ptr: Raw) extends Group(WindowOps, ptr):
  override protected def defaultCallback(): Unit = hide()
  def shown: Boolean = { check(); fltk.sys.window.Fl_Window_shown(ptr) != 0 }

object Window:
  def apply(width: Int, height: Int, title: String): Window =
    make(window.Fl_Window_new_wh(width, height, null), title)

  def apply(x: Int, y: Int, width: Int, height: Int, title: String): Window =
    make(window.Fl_Window_new(x, y, width, height, null), title)

  private def make(p: Raw, title: String): Window =
    // FLTK makes a new window the implicit "current group" that captures the
    // widgets created next. We close it at once and use `add` instead, so
    // there's no hidden global state.
    window.Fl_Window_end(p)
    val w = new Window(p)
    w.label = title
    w

/** A box showing a label (FLTK's Fl_Box; `Frame` in fltk-rs). */
final class Frame private (ptr: Raw) extends Widget(BoxOps, ptr)
object Frame:
  def apply(x: Int, y: Int, w: Int, h: Int, label: String = ""): Frame =
    widgetNew(new Frame(frame.Fl_Box_new(x, y, w, h, null)), label)

final class Button private (ptr: Raw) extends Widget(ButtonOps, ptr)
object Button:
  def apply(x: Int, y: Int, w: Int, h: Int, label: String = ""): Button =
    widgetNew(new Button(button.Fl_Button_new(x, y, w, h, null)), label)

/** Single-line text input. Its label is drawn to its left. */
final class Input private (ptr: Raw) extends Widget(InputOps, ptr):
  def value: String = { check(); val p = input.Fl_Input_value(ptr); if p == null then "" else fromCString(p) }
  def value_=(s: String): Unit = { check(); val _ = Zone(input.Fl_Input_set_value(ptr, toCString(s))) }
object Input:
  def apply(x: Int, y: Int, w: Int, h: Int, label: String = ""): Input =
    widgetNew(new Input(input.Fl_Input_new(x, y, w, h, null)), label)

/** Create unparented (call `group.add`), then copy the label in: FLTK's
  * constructors would keep our temporary C string pointer instead of copying.
  */
private def widgetNew[W <: Widget](make: => W, label: String): W =
  App.checkThread()
  group.Fl_Group_set_current(null) // no implicit parent
  val w = make
  if label.nonEmpty then w.label = label
  w
