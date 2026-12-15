package fltk.sys

import scala.scalanative.unsafe.*

/** Global app functions — cfl.h / cfl_image.h (fltk-sys: src/fl.rs, src/image.rs). */
@extern
object fl:
  def Fl_init_all(): Unit                       = extern
  def Fl_register_images(): Unit                = extern
  def Fl_open_display(): Unit                   = extern
  def Fl_lock(): CInt                           = extern
  def Fl_unlock(): Unit                         = extern
  def Fl_set_scheme(scheme: CString): CInt      = extern
  def Fl_background(r: CUnsignedChar, g: CUnsignedChar, b: CUnsignedChar): Unit = extern

  // --- event loop -----------------------------------------------------------
  // These can sit inside the OS event loop for a long (unbounded) time.
  // `@blocking` tells Scala Native's GC this thread is parked in foreign code,
  // so other threads (e.g. cats-effect workers) can still garbage collect
  // instead of waiting forever for this thread to reach a safepoint.
  @blocking def Fl_run(): CInt                  = extern
  @blocking def Fl_wait(): CInt                 = extern
  @blocking def Fl_wait_for(seconds: CDouble): CDouble = extern
  def Fl_check(): CInt                          = extern

  /** Thread-safe: makes a pending/next `Fl_wait` on the GUI thread return. */
  def Fl_awake(): Unit                          = extern

  // --- timers (callbacks run on the GUI thread, from inside Fl_wait) --------
  def Fl_add_timeout(t: CDouble, cb: CFuncPtr1[Ptr[Byte], Unit], data: Ptr[Byte]): Unit    = extern
  def Fl_repeat_timeout(t: CDouble, cb: CFuncPtr1[Ptr[Byte], Unit], data: Ptr[Byte]): Unit = extern
  def Fl_remove_timeout(cb: CFuncPtr1[Ptr[Byte], Unit], data: Ptr[Byte]): Unit             = extern
