// Ported from cfltk `examples/handler2.c`
//   https://github.com/MoAlyousef/cfltk/blob/f14494e87eb772bdb9eb6cc1881e949218f41f6e/examples/handler2.c
//   Copyright (c) 2019 Mohammed Alyousef. MIT: examples/ports/licenses/cfltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package cfltk

import scala.scalanative.unsafe.*

import fltk.sys.*

/** cfltk examples/handler2.c: a custom event number (31) sent through the
  * window with `Fl::handle` reaches a box's handler.
  */
object Handler2:
  private val Push = fltk.Event.Push.code
  private var win: Ptr[Fl_Window] = null

  private val cb: custom_handler_callback = CFuncPtr3.fromScalaFunction {
    (_: Ptr[Fl_Widget], e: CInt, _: Ptr[Byte]) =>
      if e == Handler2.Push then
        fl.Fl_handle(31, Handler2.win.asInstanceOf[Ptr[Byte]])
        1
      else 0
  }

  private val boxCb: custom_handler_callback = CFuncPtr3.fromScalaFunction {
    (w: Ptr[Fl_Widget], e: CInt, _: Ptr[Byte]) =>
      if e == 31 then
        frame.Fl_Box_set_label(w.asInstanceOf[Ptr[Fl_Box]], c"Pushed")
        1
      else 0
  }

  def main(args: Array[String]): Unit =
    win = window.Fl_Window_new(100, 100, 400, 300, null)
    val f = frame.Fl_Box_new(0, 0, 400, 200, null)
    val b = button.Fl_Button_new(160, 210, 80, 40, c"Click me")
    window.Fl_Window_end(win)
    window.Fl_Window_show(win)
    frame.Fl_Box_handle(f, boxCb, null)
    button.Fl_Button_handle(b, cb, null)
    fl.Fl_run()
