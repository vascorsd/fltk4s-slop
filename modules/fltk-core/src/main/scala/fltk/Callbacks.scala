package fltk

import scala.collection.mutable
import scala.scalanative.libc.stdlib
import scala.scalanative.unsafe.*
import scala.util.control.NonFatal

import fltk.ops.Raw
import fltk.sys.*

/** Which Scala object wraps which C++ widget. GUI thread only.
  *
  * Keyed by the C++ address, which is what every cfltk callback receives, so
  * C never has to hold anything that points into the Scala heap.
  *
  *  - widgets we created (cfltk's `Widget_Derived<T>`, via `X_new`) are
  *    removed by cfltk's deletion callback, which runs in the C++ destructor:
  *    whoever deletes them (us, a parent group, `Fl_Group::clear`, FLTK).
  *  - widgets FLTK created internally (a Scroll's scrollbars, a dialog's
  *    buttons, ...) carry an `Fl_Widget_Tracker`, FLTK's own weak pointer,
  *    because no callback tells us when those go away. Stale ones are ignored
  *    when found and removed by a sweep every so often.
  */
private[fltk] object Registry:
  private[fltk] val own     = mutable.LongMap.empty[Widget]
  private[fltk] val foreign = mutable.LongMap.empty[Widget]
  private var lookups = 0

  def addOwn(w: Widget, p: Raw): Unit     = own(p.toLong) = w
  def addForeign(w: Widget, p: Raw): Unit = foreign(p.toLong) = w

  def get(p: Raw): Option[Widget] =
    if p == null then None
    else
      lookups += 1
      if lookups % 256 == 0 then sweep()
      own.get(p.toLong).orElse(foreign.get(p.toLong).filter(!_.isDeleted))

  /** Called from the C++ destructor of a widget we created. */
  def ownDeleted(p: Raw): Unit =
    own.remove(p.toLong).foreach(_.markDeleted())

  def liveCount: Int = own.size

  private def sweep(): Unit =
    val dead = foreign.collect { case (k, w) if w.isDeleted => k }
    dead.foreach(k => foreign.remove(k).foreach(_.markDeleted()))

/** The C entry points shared by every widget, and the rules for running Scala
  * code from inside FLTK. GUI thread only.
  */
private[fltk] object Callbacks:
  /** > 0 while FLTK is inside one of our callbacks/handlers (deleting a
    * widget there must be deferred, see Widget.delete).
    */
  var depth = 0

  private[fltk] def lookup(w: Ptr[Fl_Widget]) = Registry.get(w.asInstanceOf[Raw])

  /** Widgets whose own callback is running (innermost first). FLTK keeps
    * using a menu's picked item and a browser's selected line after the
    * callback returns, so those widgets refuse changes that would free them.
    */
  private[fltk] var runningFor: List[Long] = Nil

  val onCallback: Fl_Callback = CFuncPtr2.fromScalaFunction { (w: Ptr[Fl_Widget], _: Ptr[Byte]) =>
    runningFor = w.toLong :: runningFor
    try Callbacks.guard(())(Callbacks.lookup(w).foreach(_.fireCallback()))
    finally runningFor = runningFor.tail
  }

  val onHandle: custom_handler_callback = CFuncPtr3.fromScalaFunction {
    (w: Ptr[Fl_Widget], event: CInt, _: Ptr[Byte]) =>
      Callbacks.guard(0) {
        Callbacks.lookup(w) match
          case Some(x) if x.fireHandle(Event(event)) => 1
          case _                                     => 0
      }
  }

  val onDraw: custom_draw_callback = CFuncPtr2.fromScalaFunction { (w: Ptr[Fl_Widget], _: Ptr[Byte]) =>
    Callbacks.guard(())(Callbacks.lookup(w).foreach(_.fireDraw()))
  }

  val onResize: CFuncPtr6[Ptr[Fl_Widget], CInt, CInt, CInt, CInt, Ptr[Byte], Unit] =
    CFuncPtr6.fromScalaFunction { (w: Ptr[Fl_Widget], x: CInt, y: CInt, ww: CInt, hh: CInt, _: Ptr[Byte]) =>
      Callbacks.guard(())(Callbacks.lookup(w).foreach(_.fireResize(x, y, ww, hh)))
    }

  /** Runs inside the C++ destructor: must not touch the widget. */
  val onDeleted: CFuncPtr2[Ptr[Fl_Widget], Ptr[Byte], Unit] =
    CFuncPtr2.fromScalaFunction { (w: Ptr[Fl_Widget], _: Ptr[Byte]) =>
      Callbacks.guard(())(Registry.ownDeleted(w.asInstanceOf[Raw]))
    }

  /** Never lets an exception unwind into C (undefined behaviour): non-fatal
    * ones go to [[App.onError]], fatal ones abort the process. After a
    * non-fatal one, the clip and matrix pushes (through `Draw`) and drawing
    * targets (`SurfaceDevice.pushCurrent`) the hook left behind are popped:
    * FLTK needs them balanced when a draw returns (FINDINGS 4.6).
    */
  def guard[A](fallback: A)(body: => A): A =
    depth += 1
    val clip     = Draw.clipDepth
    val matrix   = Draw.matrixDepth
    val surfaces = SurfaceDevice.depth
    try body
    catch
      case NonFatal(t) =>
        try { Draw.unwindTo(clip, matrix); SurfaceDevice.unwindTo(surfaces) }
        catch case NonFatal(u) => t.addSuppressed(u)
        App.reportError(t)
        fallback
      case t: Throwable =>
        t.printStackTrace()
        stdlib.abort()
        fallback
    finally depth -= 1

  /** [[guard]] without counting as a callback: for C entry points that run
    * library code which already reports its own errors (App's task drain).
    */
  def noUnwind(body: => Unit): Unit =
    try body
    catch
      case NonFatal(t) => App.reportError(t)
      case t: Throwable =>
        t.printStackTrace()
        stdlib.abort()
