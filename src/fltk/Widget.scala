package fltk

import cats.effect.{Deferred, IO, Resource}
import scala.collection.mutable
import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.sys.*

/** FLTK colour. RGB colours are encoded as 0xRRGGBB00. */
opaque type Color = Int
object Color:
  def rgb(r: Int, g: Int, b: Int): Color = ((r & 0xff) << 24) | ((g & 0xff) << 16) | ((b & 0xff) << 8)
  val Black: Color = rgb(0, 0, 0)
  val White: Color = rgb(255, 255, 255)
  val Red: Color   = rgb(200, 30, 30)
  val Green: Color = rgb(30, 150, 30)
  val Blue: Color  = rgb(30, 60, 200)
  extension (c: Color) private[fltk] def toC: CUnsignedInt = c.toUInt

final class WidgetDeletedException(what: String)
    extends IllegalStateException(s"$what was already deleted")

/** Common widget operations.
  *
  * Rules this class enforces for you:
  *  - every FLTK call runs on the GUI thread (via `ui`);
  *  - a widget used after it was deleted fails with
  *    [[WidgetDeletedException]] instead of crashing the process.
  */
sealed abstract class Widget private[fltk] (private[fltk] val gui: Gui, private[fltk] val id: Long):

  // --- raw C calls, implemented per widget type (like fltk-rs' macros) -----
  private[fltk] def cPtr: Ptr[Byte]
  protected def cLabel(): CString
  protected def cSetLabel(s: CString): Unit
  protected def cSetLabelSize(px: CInt): Unit
  protected def cSetLabelColor(c: CUnsignedInt): Unit
  protected def cSetColor(c: CUnsignedInt): Unit
  protected def cShow(): Unit
  protected def cHide(): Unit
  protected def cActivate(): Unit
  protected def cDeactivate(): Unit
  protected def cResize(x: CInt, y: CInt, w: CInt, h: CInt): Unit
  protected def cRedraw(): Unit
  protected def cSetCallback(cb: Fl_Callback, data: Ptr[Byte]): Unit
  protected def cDelete(): Unit

  // --- state, only touched on the GUI thread ---------------------------------
  private var alive                          = true
  private[fltk] var parent: Window | Null    = null

  protected final def ui[A](f: => A): IO[A] =
    gui.exec {
      if !alive then throw WidgetDeletedException(toString)
      f
    }

  // --- public API ------------------------------------------------------------
  def label: IO[String] = ui {
    val p = cLabel()
    if p == null then "" else fromCString(p)
  }
  def setLabel(text: String): IO[Unit]   = ui(Zone(cSetLabel(toCString(text))))
  def setLabelSize(px: Int): IO[Unit]    = ui { cSetLabelSize(px); cRedraw() }
  def setLabelColor(c: Color): IO[Unit]  = ui { cSetLabelColor(c.toC); cRedraw() }
  def setColor(c: Color): IO[Unit]       = ui { cSetColor(c.toC); cRedraw() }
  def show: IO[Unit]                     = ui(cShow())
  def hide: IO[Unit]                     = ui(cHide())
  def activate: IO[Unit]                 = ui(cActivate())
  def deactivate: IO[Unit]               = ui(cDeactivate())
  def resize(x: Int, y: Int, w: Int, h: Int): IO[Unit] = ui(cResize(x, y, w, h))
  def redraw: IO[Unit]                   = ui(cRedraw())

  /** Replaces this widget's handler. It runs as a new fiber per event. */
  protected final def onCallback(handler: IO[Unit]): IO[Unit] =
    IO(Callbacks.set(id, () => gui.fire(handler)))

  // --- lifecycle (GUI thread) ------------------------------------------------
  private[fltk] def setup(label: String): Unit =
    cSetCallback(Callbacks.trampoline, Callbacks.userData(id))
    if label.nonEmpty then Zone(cSetLabel(toCString(label)))

  /** The C++ object is gone (deleted by us or by its parent). */
  private[fltk] def markDeleted(): Unit =
    alive = false
    Callbacks.clear(id)

  private[fltk] def destroy: IO[Unit] = gui.exec {
    if alive then
      val p = parent
      if p != null then p.children -= this
      markDeleted()
      cDelete() // FLTK also detaches it from its parent
      if p != null then p.redrawNow()
  }

/** Top-level window. Create children with `frame`, `button`, `input`; they're
  * resources nested inside the window's, so they're released before it.
  */
final class Window private[fltk] (
    gui: Gui,
    id: Long,
    raw: Ptr[Fl_Window],
    closeReq: Deferred[IO, Unit]
) extends Widget(gui, id):
  import fltk.sys.window.*

  private[fltk] val children = mutable.Set.empty[Widget]

  /** Completes when the user asks to close the window (close button, Esc).
    * The window is NOT hidden automatically: your program decides.
    */
  def closeRequested: IO[Unit] = closeReq.get

  def frame(x: Int, y: Int, w: Int, h: Int, label: String = ""): Resource[IO, Frame] =
    attach(label)(id => Frame(gui, id, fltk.sys.frame.Fl_Box_new(x, y, w, h, null)))

  def button(x: Int, y: Int, w: Int, h: Int, label: String = ""): Resource[IO, Button] =
    attach(label)(id => Button(gui, id, fltk.sys.button.Fl_Button_new(x, y, w, h, null)))

  def input(x: Int, y: Int, w: Int, h: Int, label: String = ""): Resource[IO, Input] =
    attach(label)(id => Input(gui, id, fltk.sys.input.Fl_Input_new(x, y, w, h, null)))

  private def attach[W <: Widget](label: String)(create: Long => W): Resource[IO, W] =
    Resource.make(ui {
      val w = create(Callbacks.newId())
      w.setup(label)
      Fl_Window_add(raw, w.cPtr)
      w.parent = this
      children += w
      Fl_Window_redraw(raw)
      w
    })(_.destroy)

  private[fltk] def redrawNow(): Unit = Fl_Window_redraw(raw)

  override private[fltk] def markDeleted(): Unit =
    children.foreach(_.markDeleted()) // FLTK deletes children with the window
    children.clear()
    super.markDeleted()

  private[fltk] def cPtr                       = raw.asInstanceOf[Ptr[Byte]]
  protected def cLabel()                       = Fl_Window_label(raw)
  protected def cSetLabel(s: CString)          = Fl_Window_set_label(raw, s)
  protected def cSetLabelSize(px: CInt)        = Fl_Window_set_label_size(raw, px)
  protected def cSetLabelColor(c: CUnsignedInt) = Fl_Window_set_label_color(raw, c)
  protected def cSetColor(c: CUnsignedInt)     = Fl_Window_set_color(raw, c)
  protected def cShow()                        = Fl_Window_show(raw)
  protected def cHide()                        = Fl_Window_hide(raw)
  protected def cActivate()                    = Fl_Window_activate(raw)
  protected def cDeactivate()                  = Fl_Window_deactivate(raw)
  protected def cResize(x: CInt, y: CInt, w: CInt, h: CInt) = Fl_Window_resize(raw, x, y, w, h)
  protected def cRedraw()                      = Fl_Window_redraw(raw)
  protected def cSetCallback(cb: Fl_Callback, data: Ptr[Byte]) = Fl_Window_set_callback(raw, cb, data)
  protected def cDelete()                      = Fl_Window_delete(raw)

/** A static box showing a label (FLTK's Fl_Box; `frame` in fltk-rs). */
final class Frame private[fltk] (gui: Gui, id: Long, raw: Ptr[Fl_Box]) extends Widget(gui, id):
  import fltk.sys.frame.*

  def setBox(boxType: Int): IO[Unit] = ui { Fl_Box_set_box(raw, boxType); Fl_Box_redraw(raw) }

  private[fltk] def cPtr                       = raw.asInstanceOf[Ptr[Byte]]
  protected def cLabel()                       = Fl_Box_label(raw)
  protected def cSetLabel(s: CString)          = Fl_Box_set_label(raw, s)
  protected def cSetLabelSize(px: CInt)        = Fl_Box_set_label_size(raw, px)
  protected def cSetLabelColor(c: CUnsignedInt) = Fl_Box_set_label_color(raw, c)
  protected def cSetColor(c: CUnsignedInt)     = Fl_Box_set_color(raw, c)
  protected def cShow()                        = Fl_Box_show(raw)
  protected def cHide()                        = Fl_Box_hide(raw)
  protected def cActivate()                    = Fl_Box_activate(raw)
  protected def cDeactivate()                  = Fl_Box_deactivate(raw)
  protected def cResize(x: CInt, y: CInt, w: CInt, h: CInt) = Fl_Box_resize(raw, x, y, w, h)
  protected def cRedraw()                      = Fl_Box_redraw(raw)
  protected def cSetCallback(cb: Fl_Callback, data: Ptr[Byte]) = Fl_Box_set_callback(raw, cb, data)
  protected def cDelete()                      = Fl_Box_delete(raw)

final class Button private[fltk] (gui: Gui, id: Long, raw: Ptr[Fl_Button]) extends Widget(gui, id):
  import fltk.sys.button.*

  /** Runs `handler` (as a new fiber) on every click. Replaces any previous one. */
  def onClick(handler: IO[Unit]): IO[Unit] = onCallback(handler)

  /** Simulates a click (fires the handler). */
  def click: IO[Unit] = ui(Fl_Button_do_callback(raw))

  private[fltk] def cPtr                       = raw.asInstanceOf[Ptr[Byte]]
  protected def cLabel()                       = Fl_Button_label(raw)
  protected def cSetLabel(s: CString)          = Fl_Button_set_label(raw, s)
  protected def cSetLabelSize(px: CInt)        = Fl_Button_set_label_size(raw, px)
  protected def cSetLabelColor(c: CUnsignedInt) = Fl_Button_set_label_color(raw, c)
  protected def cSetColor(c: CUnsignedInt)     = Fl_Button_set_color(raw, c)
  protected def cShow()                        = Fl_Button_show(raw)
  protected def cHide()                        = Fl_Button_hide(raw)
  protected def cActivate()                    = Fl_Button_activate(raw)
  protected def cDeactivate()                  = Fl_Button_deactivate(raw)
  protected def cResize(x: CInt, y: CInt, w: CInt, h: CInt) = Fl_Button_resize(raw, x, y, w, h)
  protected def cRedraw()                      = Fl_Button_redraw(raw)
  protected def cSetCallback(cb: Fl_Callback, data: Ptr[Byte]) = Fl_Button_set_callback(raw, cb, data)
  protected def cDelete()                      = Fl_Button_delete(raw)

/** Single-line text input. Its label is drawn to the left of the box. */
final class Input private[fltk] (gui: Gui, id: Long, raw: Ptr[Fl_Input]) extends Widget(gui, id):
  import fltk.sys.input.*

  def value: IO[String] = ui {
    val p = Fl_Input_value(raw)
    if p == null then "" else fromCString(p)
  }
  def setValue(text: String): IO[Unit] = ui(Zone(Fl_Input_set_value(raw, toCString(text)))).void

  /** Runs `handler` (as a new fiber) on every edit. Replaces any previous one. */
  def onChange(handler: IO[Unit]): IO[Unit] =
    ui(Fl_Input_set_when(raw, Fl_When.Changed)) >> onCallback(handler)

  private[fltk] def cPtr                       = raw.asInstanceOf[Ptr[Byte]]
  protected def cLabel()                       = Fl_Input_label(raw)
  protected def cSetLabel(s: CString)          = Fl_Input_set_label(raw, s)
  protected def cSetLabelSize(px: CInt)        = Fl_Input_set_label_size(raw, px)
  protected def cSetLabelColor(c: CUnsignedInt) = Fl_Input_set_label_color(raw, c)
  protected def cSetColor(c: CUnsignedInt)     = Fl_Input_set_color(raw, c)
  protected def cShow()                        = Fl_Input_show(raw)
  protected def cHide()                        = Fl_Input_hide(raw)
  protected def cActivate()                    = Fl_Input_activate(raw)
  protected def cDeactivate()                  = Fl_Input_deactivate(raw)
  protected def cResize(x: CInt, y: CInt, w: CInt, h: CInt) = Fl_Input_resize(raw, x, y, w, h)
  protected def cRedraw()                      = Fl_Input_redraw(raw)
  protected def cSetCallback(cb: Fl_Callback, data: Ptr[Byte]) = Fl_Input_set_callback(raw, cb, data)
  protected def cDelete()                      = Fl_Input_delete(raw)
