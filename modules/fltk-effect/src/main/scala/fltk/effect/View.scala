package fltk.effect

import cats.effect.IO

/** Changes to widgets, collected by a view and applied together by
  * [[View.apply]]: one hop to the GUI thread for the whole view, so FLTK
  * never draws half of it. Each change is a GUI-thread action.
  */
final class Writes private[effect] (private[effect] val actions: Vector[() => Unit]):
  def ++(more: Writes): Writes = new Writes(actions ++ more.actions)
  def isEmpty: Boolean = actions.isEmpty

object Writes:
  val none: Writes = new Writes(Vector.empty)
  /** `action`, to run on the GUI thread with the view's other writes. */
  def apply(action: => Unit): Writes = new Writes(Vector(() => action))

/** Helpers for the `view` of an [[Mvu]]: write only what changed, in one
  * GUI-thread call.
  *
  * {{{
  * (prev, m) => View(gui)(
  *   View.field(prev, m)(_.count)(n => label.core.label = n.toString),
  *   input.syncValue(prev, m)(_.name),
  * )
  * }}}
  */
object View:
  /** `write(select(next))`, if that part of the model changed since `prev`
    * (always on the first view, when `prev` is None). `write` runs on the
    * GUI thread.
    */
  def field[M, A](prev: Option[M], next: M)(select: M => A)(write: A => Unit): Writes =
    val a = select(next)
    if prev.exists(p => select(p) == a) then Writes.none else Writes(write(a))

  /** Runs all the writes on the GUI thread, in order, in one `gui.exec`;
    * nothing if there are none.
    */
  def apply(gui: Gui)(writes: Writes*): IO[Unit] =
    val all = writes.iterator.flatMap(_.actions).toVector
    if all.isEmpty then IO.unit else gui.exec(all.foreach(_()))

extension [I <: fltk.InputExt](input: Widget[I])
  /** Sets the input's text only if it differs from what it holds. Setting it
    * clears the input's undo history even when the text is the same
    * (`Fl_Input_::static_value`), so a view that writes back what the user
    * typed would break Undo.
    *
    * In the view of an [[Mvu]] or [[Loop]], use the form with `prev`: this
    * one writes on every view, so the view of another message (a timer's, a
    * background task's) puts back the model's text over keystrokes whose
    * messages are still queued behind it.
    */
  def syncValue(s: String): Writes = Writes { val i = input.core; if i.value != s then i.value = s }

  /** The input's part of a view: sets its text to `select(next)` if that
    * part of the model changed since `prev` (always on the first view), and
    * only if the input shows something else. A message that doesn't change
    * the text doesn't touch the input, so what the user is typing stays,
    * with its cursor and undo, whatever messages come between.
    */
  def syncValue[M](prev: Option[M], next: M)(select: M => String): Writes =
    View.field(prev, next)(select)(s => { val i = input.core; if i.value != s then i.value = s })
