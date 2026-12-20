package cfltk

import scala.scalanative.unsafe.*

import fltk.sys.*

/** Checks [[Handler]] from outside: a push on the button is handled, and
  * labels the box "Hello".
  */
object HandlerCheck extends harness.Example:
  def source = harness.Source.cfltk("examples/handler.c")
  def run(): Unit = _root_.cfltk.Handler.main(Array.empty)

  override def selfTest(): Unit =
    val List(_, f, b) = RawFind.widgets: @unchecked // the window, the box, the button
    // handle_event runs the C++ handle(), which calls the custom handler
    val r = button.Fl_Button_handle_event(b.asInstanceOf[Ptr[Fl_Button]], fltk.Event.Push.code)
    assert(r != 0, "push not reported as handled")
    val l = RawFind.label(f)
    assert(l == "Hello", s"label is '$l'")
