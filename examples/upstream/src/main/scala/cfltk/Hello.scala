// Ported from cfltk `examples/hello.c`
//   https://github.com/MoAlyousef/cfltk/blob/f14494e87eb772bdb9eb6cc1881e949218f41f6e/examples/hello.c
//   Copyright (c) 2019 Mohammed Alyousef. MIT: examples/upstream/licenses/cfltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package cfltk

import scala.scalanative.unsafe.*

import fltk.sys.*

/** cfltk examples/hello.c, with the raw C API (`fltk.sys`), statement by statement. */
object Hello extends harness.Example:
  def source = harness.Source.cfltk("examples/hello.c")

  private var b: Ptr[Fl_Button] = null

  private val cb: Fl_Callback = CFuncPtr2.fromScalaFunction { (w: Ptr[Fl_Widget], _: Ptr[Byte]) =>
    widget.Fl_Widget_set_label(w, c"Works!") // cfltk copies labels set with set_label
  }

  def run(): Unit =
    fl.Fl_init_all()        // init all styles
    image.Fl_register_images() // necessary for image support
    fl.Fl_lock()            // necessary for multithreaded support
    val w = window.Fl_Window_new(100, 100, 400, 300, null)
    b = button.Fl_Button_new(160, 210, 80, 40, c"Click me") // string literal: static, fine to keep
    window.Fl_Window_end(w)
    window.Fl_Window_show(w)
    button.Fl_Button_set_callback(b, cb, null)
    fl.Fl_run()

  override def selfTest(): Unit =
    button.Fl_Button_do_callback(b)
    val l = fromCString(button.Fl_Button_label(b))
    assert(l == "Works!", s"label is '$l'")
