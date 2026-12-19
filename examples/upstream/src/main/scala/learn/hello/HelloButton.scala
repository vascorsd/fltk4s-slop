package learn.hello

import fltk.*
import harness.Find

/** The introduction's first program: a button that sets a text. */
object HelloButton extends harness.Example:
  def source = harness.Source.tutorial("hello/HelloButton.scala", "A first program: a button that changes a text")
  def run(): Unit = _root_.hello.HelloButton.main(Array.empty)

  override def selfTest(): Unit =
    val frame = Find.all[Frame].head
    Find.labelled[Button]("Click me!").doCallback()
    assert(frame.label == "Hello World!", frame.label)
