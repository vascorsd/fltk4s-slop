package fltk

import scala.scalanative.unsafe.Ptr

import fltk.ops.Raw
import fltk.sys.Fl_Widget

/** Handles for widgets FLTK created itself (not from Scala). */
private[fltk] object Foreign:
  /** Wraps `r` in the class of its real C++ type: `ops.widgetTypes` is
    * ordered most-derived first, so the first successful `dynamic_cast`
    * (cfltk's `X_from_dyn_ptr`) names it.
    */
  def wrap(r: Raw): Widget =
    val wp = r.asInstanceOf[Ptr[Fl_Widget]]
    val t  = fltk.ops.widgetTypes.find(_.from_dyn_ptr(wp) != null).getOrElse(fltk.ops.Fl_Widget)
    foreignWidgets(t.cName)(r)
