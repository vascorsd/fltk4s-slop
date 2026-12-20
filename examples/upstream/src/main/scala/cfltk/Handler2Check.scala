package cfltk

import scala.scalanative.unsafe.*

import fltk.sys.*

/** Checks [[Handler2]] from outside: a push on the button sends event 31
  * through the window, and the box's handler labels it "Pushed".
  */
object Handler2Check extends harness.Example:
  def source = harness.Source.cfltk("examples/handler2.c")
  def run(): Unit = _root_.cfltk.Handler2.main(Array.empty)

  override def selfTest(): Unit =
    val List(_, f, b) = RawFind.widgets: @unchecked // the window, the box, the button
    button.Fl_Button_handle_event(b.asInstanceOf[Ptr[Fl_Button]], fltk.Event.Push.code)
    val l = RawFind.label(f)
    assert(l == "Pushed", s"label is '$l'")
