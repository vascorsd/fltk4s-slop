package fltk

import scala.scalanative.unsafe.*

import fltk.sys.*

// Per-widget-type C function tables. cfltk generates the same functions for
// every widget type (Fl_Box_label, Fl_Button_label, ...) and C++ only works
// right if you call the one for the object's real type, so each widget class
// picks its table. The Rust fltk crate does the same with its impl_*! macros.
// The objects below are expanded from a single template, like C macros.

private[fltk] type Raw = Ptr[CStruct0] // all cfltk handles are opaque structs

private[fltk] trait WidgetOps:
  def label(p: Raw): CString
  def setLabel(p: Raw, s: CString): Unit
  def labelSize(p: Raw): CInt
  def setLabelSize(p: Raw, v: CInt): Unit
  def labelColor(p: Raw): CUnsignedInt
  def setLabelColor(p: Raw, v: CUnsignedInt): Unit
  def labelFont(p: Raw): CInt
  def setLabelFont(p: Raw, v: CInt): Unit
  def color(p: Raw): CUnsignedInt
  def setColor(p: Raw, v: CUnsignedInt): Unit
  def box(p: Raw): CInt
  def setBox(p: Raw, v: CInt): Unit
  def align(p: Raw): CInt
  def setAlign(p: Raw, v: CInt): Unit
  def when(p: Raw): CInt
  def setWhen(p: Raw, v: CInt): Unit
  def tooltip(p: Raw): CString
  def setTooltip(p: Raw, s: CString): Unit
  def x(p: Raw): CInt
  def y(p: Raw): CInt
  def width(p: Raw): CInt
  def height(p: Raw): CInt
  def resize(p: Raw, x: CInt, y: CInt, w: CInt, h: CInt): Unit
  def show(p: Raw): Unit
  def hide(p: Raw): Unit
  def visible(p: Raw): Boolean
  def activate(p: Raw): Unit
  def deactivate(p: Raw): Unit
  def active(p: Raw): Boolean
  def redraw(p: Raw): Unit
  def doCallback(p: Raw): Unit
  def setCallback(p: Raw, cb: Fl_Callback, data: Ptr[Byte]): Unit
  def handle(p: Raw, cb: custom_handler_callback, data: Ptr[Byte]): Unit
  def delete(p: Raw): Unit

private[fltk] trait GroupOps extends WidgetOps:
  def add(p: Raw, child: Raw): Unit
  def remove(p: Raw, child: Raw): Unit
  def resizable(p: Raw, child: Raw): Unit

private[fltk] object BoxOps extends WidgetOps:
  import fltk.sys.frame.*
  def label(p: Raw)                                  = Fl_Box_label(p)
  def setLabel(p: Raw, s: CString)                   = Fl_Box_set_label(p, s)
  def labelSize(p: Raw)                              = Fl_Box_label_size(p)
  def setLabelSize(p: Raw, v: CInt)                  = Fl_Box_set_label_size(p, v)
  def labelColor(p: Raw)                             = Fl_Box_label_color(p)
  def setLabelColor(p: Raw, v: CUnsignedInt)         = Fl_Box_set_label_color(p, v)
  def labelFont(p: Raw)                              = Fl_Box_label_font(p)
  def setLabelFont(p: Raw, v: CInt)                  = Fl_Box_set_label_font(p, v)
  def color(p: Raw)                                  = Fl_Box_color(p)
  def setColor(p: Raw, v: CUnsignedInt)              = Fl_Box_set_color(p, v)
  def box(p: Raw)                                    = Fl_Box_box(p)
  def setBox(p: Raw, v: CInt)                        = Fl_Box_set_box(p, v)
  def align(p: Raw)                                  = Fl_Box_align(p)
  def setAlign(p: Raw, v: CInt)                      = Fl_Box_set_align(p, v)
  def when(p: Raw)                                   = Fl_Box_when(p)
  def setWhen(p: Raw, v: CInt)                       = Fl_Box_set_when(p, v)
  def tooltip(p: Raw)                                = Fl_Box_tooltip(p)
  def setTooltip(p: Raw, s: CString)                 = Fl_Box_set_tooltip(p, s)
  def x(p: Raw)                                      = Fl_Box_x(p)
  def y(p: Raw)                                      = Fl_Box_y(p)
  def width(p: Raw)                                  = Fl_Box_width(p)
  def height(p: Raw)                                 = Fl_Box_height(p)
  def resize(p: Raw, x: CInt, y: CInt, w: CInt, h: CInt) = Fl_Box_resize(p, x, y, w, h)
  def show(p: Raw)                                   = Fl_Box_show(p)
  def hide(p: Raw)                                   = Fl_Box_hide(p)
  def visible(p: Raw)                                = Fl_Box_visible(p) != 0
  def activate(p: Raw)                               = Fl_Box_activate(p)
  def deactivate(p: Raw)                             = Fl_Box_deactivate(p)
  def active(p: Raw)                                 = Fl_Box_active(p).toInt != 0
  def redraw(p: Raw)                                 = Fl_Box_redraw(p)
  def doCallback(p: Raw)                             = Fl_Box_do_callback(p)
  def setCallback(p: Raw, cb: Fl_Callback, data: Ptr[Byte]) = Fl_Box_set_callback(p, cb, data)
  def handle(p: Raw, cb: custom_handler_callback, data: Ptr[Byte]) = Fl_Box_handle(p, cb, data)
  def delete(p: Raw)                                 = Fl_Box_delete(p)

private[fltk] object ButtonOps extends WidgetOps:
  import fltk.sys.button.*
  def label(p: Raw)                                  = Fl_Button_label(p)
  def setLabel(p: Raw, s: CString)                   = Fl_Button_set_label(p, s)
  def labelSize(p: Raw)                              = Fl_Button_label_size(p)
  def setLabelSize(p: Raw, v: CInt)                  = Fl_Button_set_label_size(p, v)
  def labelColor(p: Raw)                             = Fl_Button_label_color(p)
  def setLabelColor(p: Raw, v: CUnsignedInt)         = Fl_Button_set_label_color(p, v)
  def labelFont(p: Raw)                              = Fl_Button_label_font(p)
  def setLabelFont(p: Raw, v: CInt)                  = Fl_Button_set_label_font(p, v)
  def color(p: Raw)                                  = Fl_Button_color(p)
  def setColor(p: Raw, v: CUnsignedInt)              = Fl_Button_set_color(p, v)
  def box(p: Raw)                                    = Fl_Button_box(p)
  def setBox(p: Raw, v: CInt)                        = Fl_Button_set_box(p, v)
  def align(p: Raw)                                  = Fl_Button_align(p)
  def setAlign(p: Raw, v: CInt)                      = Fl_Button_set_align(p, v)
  def when(p: Raw)                                   = Fl_Button_when(p)
  def setWhen(p: Raw, v: CInt)                       = Fl_Button_set_when(p, v)
  def tooltip(p: Raw)                                = Fl_Button_tooltip(p)
  def setTooltip(p: Raw, s: CString)                 = Fl_Button_set_tooltip(p, s)
  def x(p: Raw)                                      = Fl_Button_x(p)
  def y(p: Raw)                                      = Fl_Button_y(p)
  def width(p: Raw)                                  = Fl_Button_width(p)
  def height(p: Raw)                                 = Fl_Button_height(p)
  def resize(p: Raw, x: CInt, y: CInt, w: CInt, h: CInt) = Fl_Button_resize(p, x, y, w, h)
  def show(p: Raw)                                   = Fl_Button_show(p)
  def hide(p: Raw)                                   = Fl_Button_hide(p)
  def visible(p: Raw)                                = Fl_Button_visible(p) != 0
  def activate(p: Raw)                               = Fl_Button_activate(p)
  def deactivate(p: Raw)                             = Fl_Button_deactivate(p)
  def active(p: Raw)                                 = Fl_Button_active(p).toInt != 0
  def redraw(p: Raw)                                 = Fl_Button_redraw(p)
  def doCallback(p: Raw)                             = Fl_Button_do_callback(p)
  def setCallback(p: Raw, cb: Fl_Callback, data: Ptr[Byte]) = Fl_Button_set_callback(p, cb, data)
  def handle(p: Raw, cb: custom_handler_callback, data: Ptr[Byte]) = Fl_Button_handle(p, cb, data)
  def delete(p: Raw)                                 = Fl_Button_delete(p)

private[fltk] object InputOps extends WidgetOps:
  import fltk.sys.input.*
  def label(p: Raw)                                  = Fl_Input_label(p)
  def setLabel(p: Raw, s: CString)                   = Fl_Input_set_label(p, s)
  def labelSize(p: Raw)                              = Fl_Input_label_size(p)
  def setLabelSize(p: Raw, v: CInt)                  = Fl_Input_set_label_size(p, v)
  def labelColor(p: Raw)                             = Fl_Input_label_color(p)
  def setLabelColor(p: Raw, v: CUnsignedInt)         = Fl_Input_set_label_color(p, v)
  def labelFont(p: Raw)                              = Fl_Input_label_font(p)
  def setLabelFont(p: Raw, v: CInt)                  = Fl_Input_set_label_font(p, v)
  def color(p: Raw)                                  = Fl_Input_color(p)
  def setColor(p: Raw, v: CUnsignedInt)              = Fl_Input_set_color(p, v)
  def box(p: Raw)                                    = Fl_Input_box(p)
  def setBox(p: Raw, v: CInt)                        = Fl_Input_set_box(p, v)
  def align(p: Raw)                                  = Fl_Input_align(p)
  def setAlign(p: Raw, v: CInt)                      = Fl_Input_set_align(p, v)
  def when(p: Raw)                                   = Fl_Input_when(p)
  def setWhen(p: Raw, v: CInt)                       = Fl_Input_set_when(p, v)
  def tooltip(p: Raw)                                = Fl_Input_tooltip(p)
  def setTooltip(p: Raw, s: CString)                 = Fl_Input_set_tooltip(p, s)
  def x(p: Raw)                                      = Fl_Input_x(p)
  def y(p: Raw)                                      = Fl_Input_y(p)
  def width(p: Raw)                                  = Fl_Input_width(p)
  def height(p: Raw)                                 = Fl_Input_height(p)
  def resize(p: Raw, x: CInt, y: CInt, w: CInt, h: CInt) = Fl_Input_resize(p, x, y, w, h)
  def show(p: Raw)                                   = Fl_Input_show(p)
  def hide(p: Raw)                                   = Fl_Input_hide(p)
  def visible(p: Raw)                                = Fl_Input_visible(p) != 0
  def activate(p: Raw)                               = Fl_Input_activate(p)
  def deactivate(p: Raw)                             = Fl_Input_deactivate(p)
  def active(p: Raw)                                 = Fl_Input_active(p).toInt != 0
  def redraw(p: Raw)                                 = Fl_Input_redraw(p)
  def doCallback(p: Raw)                             = Fl_Input_do_callback(p)
  def setCallback(p: Raw, cb: Fl_Callback, data: Ptr[Byte]) = Fl_Input_set_callback(p, cb, data)
  def handle(p: Raw, cb: custom_handler_callback, data: Ptr[Byte]) = Fl_Input_handle(p, cb, data)
  def delete(p: Raw)                                 = Fl_Input_delete(p)

private[fltk] object WindowOps extends GroupOps:
  import fltk.sys.window.*
  def label(p: Raw)                                  = Fl_Window_label(p)
  def setLabel(p: Raw, s: CString)                   = Fl_Window_set_label(p, s)
  def labelSize(p: Raw)                              = Fl_Window_label_size(p)
  def setLabelSize(p: Raw, v: CInt)                  = Fl_Window_set_label_size(p, v)
  def labelColor(p: Raw)                             = Fl_Window_label_color(p)
  def setLabelColor(p: Raw, v: CUnsignedInt)         = Fl_Window_set_label_color(p, v)
  def labelFont(p: Raw)                              = Fl_Window_label_font(p)
  def setLabelFont(p: Raw, v: CInt)                  = Fl_Window_set_label_font(p, v)
  def color(p: Raw)                                  = Fl_Window_color(p)
  def setColor(p: Raw, v: CUnsignedInt)              = Fl_Window_set_color(p, v)
  def box(p: Raw)                                    = Fl_Window_box(p)
  def setBox(p: Raw, v: CInt)                        = Fl_Window_set_box(p, v)
  def align(p: Raw)                                  = Fl_Window_align(p)
  def setAlign(p: Raw, v: CInt)                      = Fl_Window_set_align(p, v)
  def when(p: Raw)                                   = Fl_Window_when(p)
  def setWhen(p: Raw, v: CInt)                       = Fl_Window_set_when(p, v)
  def tooltip(p: Raw)                                = Fl_Window_tooltip(p)
  def setTooltip(p: Raw, s: CString)                 = Fl_Window_set_tooltip(p, s)
  def x(p: Raw)                                      = Fl_Window_x(p)
  def y(p: Raw)                                      = Fl_Window_y(p)
  def width(p: Raw)                                  = Fl_Window_width(p)
  def height(p: Raw)                                 = Fl_Window_height(p)
  def resize(p: Raw, x: CInt, y: CInt, w: CInt, h: CInt) = Fl_Window_resize(p, x, y, w, h)
  def show(p: Raw)                                   = Fl_Window_show(p)
  def hide(p: Raw)                                   = Fl_Window_hide(p)
  def visible(p: Raw)                                = Fl_Window_visible(p) != 0
  def activate(p: Raw)                               = Fl_Window_activate(p)
  def deactivate(p: Raw)                             = Fl_Window_deactivate(p)
  def active(p: Raw)                                 = Fl_Window_active(p).toInt != 0
  def redraw(p: Raw)                                 = Fl_Window_redraw(p)
  def doCallback(p: Raw)                             = Fl_Window_do_callback(p)
  def setCallback(p: Raw, cb: Fl_Callback, data: Ptr[Byte]) = Fl_Window_set_callback(p, cb, data)
  def handle(p: Raw, cb: custom_handler_callback, data: Ptr[Byte]) = Fl_Window_handle(p, cb, data)
  def delete(p: Raw)                                 = Fl_Window_delete(p)
  def add(p: Raw, child: Raw)                        = Fl_Window_add(p, child.asInstanceOf[Ptr[Byte]])
  def remove(p: Raw, child: Raw)                     = Fl_Window_remove(p, child.asInstanceOf[Ptr[Byte]])
  def resizable(p: Raw, child: Raw)                  = Fl_Window_resizable(p, child.asInstanceOf[Ptr[Byte]])

