package cfltk

import scala.scalanative.unsafe.*

import fltk.sys.*
import harness.Find

/** Checks [[Deleter]] from outside: a click deletes the button from the
  * window, and its deletion callback runs (it prints "deleted").
  */
object DeleterCheck extends harness.Example:
  def source = harness.Source.cfltk("examples/deleter.c")
  def run(): Unit = Find.keepingOutput(_root_.cfltk.Deleter.main(Array.empty))

  override def selfTest(): Unit =
    button.Fl_Button_do_callback(RawFind.labelled("Click me").asInstanceOf[Ptr[Fl_Button]])
    assert(Find.printed == List("deleted"), s"deletion callback: ${Find.printed}")
    assert(window.Fl_Window_children(RawFind.window) == 0, "button still in the window")
