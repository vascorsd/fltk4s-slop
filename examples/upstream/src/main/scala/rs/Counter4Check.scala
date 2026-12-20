package rs

import fltk.*
import harness.Find

/** Checks [[Counter4]] from outside: - - + shows -1, which needs the
  * model's custom event to reach the frame's handler.
  */
object Counter4Check extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/counter4.rs")
  def run(): Unit = _root_.rs.Counter4.main(Array.empty)

  override def selfTest(): Unit =
    val frame  = Find.all[Frame].head
    val butDec = Find.labelled[Button]("-")
    butDec.doCallback(); butDec.doCallback(); Find.labelled[Button]("+").doCallback()
    // The label only changes if the custom event reached the frame.
    assert(frame.label == "-1", s"label '${frame.label}'")
