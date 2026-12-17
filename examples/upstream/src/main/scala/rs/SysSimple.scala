// Ported from fltk-rs `fltk-sys/examples/sys_simple.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk-sys/examples/sys_simple.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import scala.scalanative.unsafe.*

import fltk.sys.*

/** fltk-sys examples/sys_simple.rs: the raw layer, like Rust's fltk-sys. */
object SysSimple extends harness.Example:
  def source = harness.Source.fltkRs("fltk-sys/examples/sys_simple.rs")

  private var frm: Ptr[Fl_Box]    = null
  private var but: Ptr[Fl_Button] = null

  private val cb: Fl_Callback = CFuncPtr2.fromScalaFunction { (_: Ptr[Fl_Widget], data: Ptr[Byte]) =>
    frame.Fl_Box_set_label(data.asInstanceOf[Ptr[Fl_Box]], c"Hello World")
  }

  def run(): Unit =
    fl.Fl_init_all()
    image.Fl_register_images()
    fl.Fl_lock()
    val win = window.Fl_Window_new(100, 100, 400, 300, c"Window")
    frm = frame.Fl_Box_new(0, 0, 400, 200, null)
    but = button.Fl_Button_new(160, 220, 80, 40, c"Click")
    window.Fl_Window_end(win)
    window.Fl_Window_show(win)
    button.Fl_Button_set_callback(but, cb, frm.asInstanceOf[Ptr[Byte]])
    fl.Fl_run()

  override def selfTest(): Unit =
    button.Fl_Button_do_callback(but)
    val l = fromCString(frame.Fl_Box_label(frm))
    assert(l == "Hello World", s"label is '$l'")
