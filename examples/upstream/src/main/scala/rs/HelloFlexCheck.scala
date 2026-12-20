package rs

import fltk.*
import harness.Find

/** Checks [[HelloFlex]] from outside: the button sets the text, and the
  * Flex's margins and fixed height place it.
  */
object HelloFlexCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/hello_flex.rs")
  def run(): Unit = _root_.rs.HelloFlex.main(Array.empty)

  override def selfTest(): Unit =
    val frame = Find.all[Frame].head
    val but   = Find.labelled[Button]("Click me!")
    but.doCallback()
    assert(frame.label == "Hello world", s"label is '${frame.label}'")
    assert(but.h == 40 && but.w == 160 && but.y + but.h == 220, s"button ${but.x},${but.y},${but.w},${but.h}")
