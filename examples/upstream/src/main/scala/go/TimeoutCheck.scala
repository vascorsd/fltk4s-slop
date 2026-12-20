package go

import fltk.*
import harness.Find

/** Checks [[Timeout]] from outside: after a click, "test" is printed every
  * 2 seconds, at least twice (the timeout re-arms) and never more often.
  */
object TimeoutCheck extends harness.Example:
  def source = harness.Source.goFltk("examples/timeout/main.go")
  def run(): Unit = Find.keepingOutput(_root_.go.Timeout.main(Array.empty))
  override def minSmokeSeconds = 5.0

  private var started = 0L

  override def selfTest(): Unit =
    started = System.nanoTime()
    Find.labelled[Button]("Test").doCallback()

  // One tick per period since the click. repeat() keeps the cadence, so never
  // more than that; a loaded machine may deliver one late, but not none.
  override def finalCheck(): Unit =
    val ticks    = Find.printed.count(_ == "test")
    val expected = ((System.nanoTime() - started) / 1e9 / _root_.go.Timeout.Period).toInt
    assert(ticks <= expected + 1 && ticks >= 2, s"$ticks ticks, expected $expected")
