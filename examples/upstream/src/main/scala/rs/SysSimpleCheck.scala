package rs

import fltk.*
import harness.Find

/** Checks [[SysSimple]] from outside: the button's raw callback sets the
  * frame's label.
  */
object SysSimpleCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk-sys/examples/sys_simple.rs")
  def run(): Unit = _root_.rs.SysSimple.main(Array.empty)

  override def selfTest(): Unit =
    val frame = Find.all[Frame].head
    assert(frame.label == "", s"label is '${frame.label}' before the click")
    Find.labelled[Button]("Click").doCallback()
    assert(frame.label == "Hello World", s"label is '${frame.label}'")
