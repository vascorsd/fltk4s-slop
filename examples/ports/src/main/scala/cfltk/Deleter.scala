// Ported from cfltk `examples/deleter.c`
//   https://github.com/MoAlyousef/cfltk/blob/f14494e87eb772bdb9eb6cc1881e949218f41f6e/examples/deleter.c
//   Copyright (c) 2019 Mohammed Alyousef. MIT: examples/ports/licenses/cfltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package cfltk

import scala.scalanative.unsafe.*

import fltk.sys.*

/** cfltk examples/deleter.c: a button deletes itself from its own callback,
  * and its deletion callback runs. FLTK 1.4's `do_callback` checks with a
  * widget tracker that the widget survived before touching it again, so the
  * immediate delete is safe here (the idiomatic layer still defers it).
  */
object Deleter:
  private val cb: Fl_Callback = CFuncPtr2.fromScalaFunction { (wd: Ptr[Fl_Widget], _: Ptr[Byte]) =>
    val parent = widget.Fl_Widget_parent(wd)
    widget.Fl_Widget_delete(wd)
    group.Fl_Group_redraw(parent.asInstanceOf[Ptr[Fl_Group]])
  }

  private val dcb: CFuncPtr2[Ptr[Fl_Widget], Ptr[Byte], Unit] =
    CFuncPtr2.fromScalaFunction { (_: Ptr[Fl_Widget], _: Ptr[Byte]) =>
      println("deleted")
    }

  def main(args: Array[String]): Unit =
    fl.Fl_init_all()
    image.Fl_register_images()
    fl.Fl_lock()
    val w = window.Fl_Window_new(100, 100, 400, 300, null)
    val b = button.Fl_Button_new(160, 210, 80, 40, c"Click me")
    button.Fl_Button_set_deletion_callback(b, dcb, b.asInstanceOf[Ptr[Byte]])
    window.Fl_Window_end(w)
    window.Fl_Window_show(w)
    button.Fl_Button_set_callback(b, cb, null)
    fl.Fl_run()
