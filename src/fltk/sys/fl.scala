package fltk.sys

import scala.scalanative.unsafe.*

/** Global app functions — cfl.h / cfl_image.h (fltk-sys: src/fl.rs, src/image.rs). */
@extern
object fl:
  def Fl_init_all(): Unit                       = extern
  def Fl_register_images(): Unit                = extern
  def Fl_lock(): CInt                           = extern
  def Fl_unlock(): Unit                         = extern
  def Fl_run(): CInt                            = extern
  def Fl_check(): CInt                          = extern
  def Fl_set_scheme(scheme: CString): CInt      = extern
  def Fl_background(r: CUnsignedChar, g: CUnsignedChar, b: CUnsignedChar): Unit = extern
