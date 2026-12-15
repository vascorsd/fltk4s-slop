package fltk

import scala.collection.mutable
import scala.scalanative.libc.stdlib
import scala.scalanative.runtime.{fromRawPtr, Intrinsics}
import scala.scalanative.unsafe.*
import scala.util.control.NonFatal

import fltk.sys.*

/** Bridges FLTK's C callbacks to Scala widgets.
  *
  * FLTK stores a `(function pointer, void* user_data)` per widget. Every
  * widget gets the same two static C functions below, and `user_data` is just
  * the widget's integer id in `live`. So C never holds a pointer to a Scala
  * object (the GC can't see C memory), and this table keeps the Scala side of
  * every live C++ widget reachable.
  *
  * GUI thread only, like everything FLTK.
  */
private[fltk] object Callbacks:
  private val live   = mutable.LongMap.empty[Widget]
  private var nextId = 1L

  /** > 0 while FLTK is inside one of our callbacks/handlers. */
  private[fltk] var depth = 0

  def register(w: Widget): Long =
    val id = nextId
    nextId += 1
    live(id) = w
    id

  def unregister(id: Long): Unit = live -= id

  def userData(id: Long): Ptr[Byte] = fromRawPtr[Byte](Intrinsics.castLongToRawPtr(id))

  val onCallback: Fl_Callback = CFuncPtr2.fromScalaFunction { (_: Ptr[Fl_Widget], data: Ptr[Byte]) =>
    Callbacks.guard(()) {
      Callbacks.live.get(data.toLong).foreach(_.fireCallback())
    }
  }

  val onHandle: custom_handler_callback = CFuncPtr3.fromScalaFunction {
    (_: Ptr[Fl_Widget], event: CInt, data: Ptr[Byte]) =>
      Callbacks.guard(0) {
        Callbacks.live.get(data.toLong) match
          case Some(w) if w.fireHandle(Event.fromC(event)) => 1
          case _                                           => 0
      }
  }

  /** Never let an exception unwind into C (undefined behaviour). */
  private def guard[A](fallback: A)(body: => A): A =
    depth += 1
    try body
    catch
      case NonFatal(t) =>
        t.printStackTrace()
        fallback
      case t: Throwable =>
        t.printStackTrace()
        stdlib.abort()
        fallback
    finally depth -= 1
