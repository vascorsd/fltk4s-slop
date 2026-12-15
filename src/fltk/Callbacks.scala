package fltk

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import scala.scalanative.libc.stdlib
import scala.scalanative.unsafe.*
import scala.scalanative.runtime.{fromRawPtr, Intrinsics}
import scala.util.control.NonFatal

import fltk.sys.*

/** Bridges FLTK's C callbacks to Scala.
  *
  * FLTK stores a `(function pointer, void* user_data)` per widget. We register
  * ONE static C function (`trampoline`) for every widget and use `user_data`
  * as a plain integer id into this table. So C never holds a reference to a
  * Scala object (which the GC can't see), and removing a handler is a map
  * removal.
  *
  * The trampoline runs on the GUI thread, inside `Fl_wait()`. It must be quick
  * and must never throw into C: it only hands the work over to cats-effect.
  */
private[fltk] object Callbacks:
  private val handlers = ConcurrentHashMap[Long, Runnable]()
  private val ids      = AtomicLong(1L)

  def newId(): Long                    = ids.getAndIncrement()
  def set(id: Long, h: Runnable): Unit = handlers.put(id, h)
  def clear(id: Long): Unit            = handlers.remove(id)

  def userData(id: Long): Ptr[Byte] = fromRawPtr[Byte](Intrinsics.castLongToRawPtr(id))

  val trampoline: Fl_Callback = CFuncPtr2.fromScalaFunction {
    (_: Ptr[Fl_Widget], data: Ptr[Byte]) =>
      try
        val h = handlers.get(data.toLong)
        if h != null then h.run()
      catch
        case NonFatal(t) => t.printStackTrace()
        case t           => // unwinding into C is undefined behaviour: die loudly
          t.printStackTrace()
          stdlib.abort()
  }
