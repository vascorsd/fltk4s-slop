// Ported from cfltk `examples/handler.c`
//   https://github.com/MoAlyousef/cfltk/blob/f14494e87eb772bdb9eb6cc1881e949218f41f6e/examples/handler.c
//   Copyright (c) 2019 Mohammed Alyousef. MIT: examples/ports/licenses/cfltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package cfltk

import scala.scalanative.unsafe.*

import fltk.sys.*

/** cfltk examples/handler.c: a custom event handler on a button. */
object Handler:
  private val Push = fltk.Event.Push.code

  private val cb: custom_handler_callback = CFuncPtr3.fromScalaFunction {
    (_: Ptr[Fl_Widget], e: CInt, data: Ptr[Byte]) =>
      if e == Handler.Push then
        frame.Fl_Box_set_label(data.asInstanceOf[Ptr[Fl_Box]], c"Hello")
        1 // return 1 when handled, 0 otherwise
      else 0
  }

  def main(args: Array[String]): Unit =
    val w = window.Fl_Window_new(100, 100, 400, 300, null)
    val f = frame.Fl_Box_new(0, 0, 400, 200, null)
    val b = button.Fl_Button_new(160, 210, 80, 40, c"Click me")
    window.Fl_Window_end(w)
    window.Fl_Window_show(w)
    button.Fl_Button_handle(b, cb, f.asInstanceOf[Ptr[Byte]])
    fl.Fl_run()
