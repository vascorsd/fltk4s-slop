package cfltk

import scala.scalanative.unsafe.*

import fltk.sys.*

/** Checks [[Hello]] from outside: a click relabels the button "Works!". */
object HelloCheck extends harness.Example:
  def source = harness.Source.cfltk("examples/hello.c")
  def run(): Unit = _root_.cfltk.Hello.main(Array.empty)

  override def selfTest(): Unit =
    val b = RawFind.labelled("Click me").asInstanceOf[Ptr[Fl_Button]]
    button.Fl_Button_do_callback(b)
    val l = fromCString(button.Fl_Button_label(b))
    assert(l == "Works!", s"label is '$l'")
