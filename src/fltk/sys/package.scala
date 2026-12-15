package fltk.sys

import scala.scalanative.unsafe.*

// Opaque C handles from cfltk (`typedef struct Fl_Window Fl_Window;` etc).
// They are never dereferenced from Scala, only passed back to C as Ptr[_].
type Fl_Widget = CStruct0
type Fl_Window = CStruct0
type Fl_Box    = CStruct0
type Fl_Button = CStruct0
type Fl_Input  = CStruct0

/** `typedef void(Fl_Callback)(Fl_Widget *, void *);` (cfl_macros.h) */
type Fl_Callback = CFuncPtr2[Ptr[Fl_Widget], Ptr[Byte], Unit]

/** Subset of `enum Fl_Font` (cfl_enums.h). */
object Fl_Font:
  final val Helvetica     = 0
  final val HelveticaBold = 1
  final val Courier       = 4
  final val Times         = 8

/** Subset of FLTK's `Fl_Boxtype` (FL/Enumerations.H). */
object Fl_BoxType:
  final val NoBox       = 0
  final val FlatBox     = 1
  final val UpBox       = 2
  final val DownBox     = 3
  final val EngravedBox = 10

/** Subset of FLTK's `Fl_When` (FL/Enumerations.H). */
object Fl_When:
  final val Never      = 0
  final val Changed    = 1
  final val NotChanged = 2
  final val Release    = 4
  final val EnterKey   = 8
