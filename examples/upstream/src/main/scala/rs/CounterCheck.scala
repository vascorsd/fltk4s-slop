package rs

import fltk.*
import harness.Find

/** Checks [[Counter]] from outside: + + - shows 1, and the Flex lays the
  * three widgets out in a column inside its margins.
  */
object CounterCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/counter.rs")
  def run(): Unit = _root_.rs.Counter.main(Array.empty)

  override def selfTest(): Unit =
    val butInc = Find.labelled[Button]("+")
    val butDec = Find.labelled[Button]("-")
    val frame  = Find.all[Frame].head
    butInc.doCallback(); butInc.doCallback(); butDec.doCallback()
    assert(frame.label == "1", s"label '${frame.label}'")
    // The Flex laid the three children out in a column inside the margins.
    assert(butInc.x == 30 && butInc.w == 100, s"inc at x=${butInc.x} w=${butInc.w}")
    assert(frame.y >= butInc.y + butInc.h && butDec.y >= frame.y + frame.h, "not a column")
    assert(butDec.y + butDec.h == 160, s"dec bottom ${butDec.y + butDec.h}")
