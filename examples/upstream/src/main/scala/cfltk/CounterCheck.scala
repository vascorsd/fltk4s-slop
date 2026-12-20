package cfltk

import scala.scalanative.unsafe.*

import fltk.sys.*

/** Checks [[Counter]] from outside: three clicks count to 3. */
object CounterCheck extends harness.Example:
  def source = harness.Source.cfltk("examples/counter.c")
  def run(): Unit = _root_.cfltk.Counter.main(Array.empty)

  override def selfTest(): Unit =
    val count = RawFind.labelled("0")
    val but   = RawFind.labelled("@+6plus").asInstanceOf[Ptr[Fl_Button]]
    for _ <- 1 to 3 do button.Fl_Button_do_callback(but)
    val l = RawFind.label(count)
    assert(l == "3", s"count is '$l'")
