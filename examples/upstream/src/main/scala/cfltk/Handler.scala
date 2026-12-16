package cfltk

import scala.scalanative.unsafe.*

import fltk.sys.*

/** cfltk examples/handler.c: a custom event handler on a button. */
object Handler extends harness.Example:
  def source = "cfltk/examples/handler.c"

  private val Push = fltk.Event.Push.code
  private var f: Ptr[Fl_Box]    = null
  private var b: Ptr[Fl_Button] = null

  private val cb: custom_handler_callback = CFuncPtr3.fromScalaFunction {
    (_: Ptr[Fl_Widget], e: CInt, data: Ptr[Byte]) =>
      if e == Handler.Push then
        frame.Fl_Box_set_label(data.asInstanceOf[Ptr[Fl_Box]], c"Hello")
        1 // return 1 when handled, 0 otherwise
      else 0
  }

  def run(): Unit =
    val w = window.Fl_Window_new(100, 100, 400, 300, null)
    f = frame.Fl_Box_new(0, 0, 400, 200, null)
    b = button.Fl_Button_new(160, 210, 80, 40, c"Click me")
    window.Fl_Window_end(w)
    window.Fl_Window_show(w)
    button.Fl_Button_handle(b, cb, f.asInstanceOf[Ptr[Byte]])
    fl.Fl_run()

  override def selfTest(): Unit =
    // handle_event runs the C++ handle(), which calls the custom handler
    val r = button.Fl_Button_handle_event(b, Push)
    assert(r != 0, "push not reported as handled")
    val l = fromCString(frame.Fl_Box_label(f))
    assert(l == "Hello", s"label is '$l'")
