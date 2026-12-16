package rs

import scala.scalanative.unsafe.*

import fltk.sys.*

/** fltk-sys examples/sys_simple.rs: the raw layer, like Rust's fltk-sys. */
object SysSimple extends harness.Example:
  def source = "fltk-rs/fltk-sys/examples/sys_simple.rs"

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
