package rs

import fltk.*
import harness.Find

/** Checks [[Counter2]] from outside: five + and one - reach the program's
  * `waitEvent` loop, which shows 4.
  */
object Counter2Check extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/counter2.rs")
  def run(): Unit = _root_.rs.Counter2.main(Array.empty)

  private var frame: Frame = null

  // The loop handles the messages after this timer returns; checked at the end.
  override def selfTest(): Unit =
    frame = Find.all[Frame].head
    val butInc = Find.labelled[Button]("+")
    for _ <- 1 to 5 do butInc.doCallback()
    Find.labelled[Button]("-").doCallback()

  override def finalCheck(): Unit =
    assert(frame.label == "4", s"label '${frame.label}'")
