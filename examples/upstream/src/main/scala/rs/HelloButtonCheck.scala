package rs

import fltk.*
import harness.Find

/** Checks [[HelloButton]] from outside: clicking the button sets the text. */
object HelloButtonCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/hello_button.rs")
  def run(): Unit = _root_.rs.HelloButton.main(Array.empty)

  override def selfTest(): Unit =
    val frame = Find.all[Frame].head
    Find.labelled[Button]("Click me!").doCallback()
    assert(frame.label == "Hello World!", s"label is '${frame.label}'")
