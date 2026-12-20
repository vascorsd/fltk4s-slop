package rs

import fltk.*
import harness.Find

/** Checks [[Messages]] from outside, with its real 1 s worker: after three
  * seconds the frame has counted up by 2 at least three times.
  */
object MessagesCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/messages.rs")
  def run(): Unit = _root_.rs.Messages.main(Array.empty)
  override def minSmokeSeconds = 3.5

  private var frame: Frame = null

  override def selfTest(): Unit =
    frame = Find.all[Frame].head

  override def finalCheck(): Unit =
    val n = frame.label.toInt
    assert(n >= 6 && n % 2 == 0, s"label '${frame.label}'")
