package cfltk

import scala.scalanative.unsafe.*

import fltk.sys.*

/** Checks [[CThreads]] from outside: after a click, the writer thread has
  * changed the label many times by the deadline, while the GUI thread made
  * garbage: the GC must be able to stop the world with a worker waiting in
  * `Fl_lock`.
  */
object CThreadsCheck extends harness.Example:
  def source = harness.Source.cfltk("examples/cthreads.cpp")
  def run(): Unit = _root_.cfltk.CThreads.main(Array.empty)

  private var box: Ptr[Fl_Widget] = null

  override def selfTest(): Unit =
    box = RawFind.labelled("Hello")
    button.Fl_Button_do_callback(RawFind.labelled("Click").asInstanceOf[Ptr[Fl_Button]])

  override def finalCheck(): Unit =
    // Garbage on the GUI thread while the writer competes for the lock.
    var junk = 0
    for _ <- 1 to 200 do junk += List.fill(1000)(new Array[Byte](64)).size
    // the writer sets "Hello <i>" for i = 0, 1, ... every 10 ms
    val l = RawFind.label(box)
    assert(l.startsWith("Hello ") && l.stripPrefix("Hello ").toIntOption.exists(_ >= 10), s"label '$l'")
