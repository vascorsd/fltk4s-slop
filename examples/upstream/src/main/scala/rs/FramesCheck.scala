package rs

import fltk.*
import harness.Find

/** Checks [[Frames]] from outside: 53 frames, each labelled with its box
  * type's name and laid out 75 px high.
  */
object FramesCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/frames.rs")
  def run(): Unit = _root_.rs.Frames.main(Array.empty)

  override def selfTest(): Unit =
    val frames = Find.all[Frame]
    assert(frames.length == 53, s"${frames.length} frames")
    assert(frames(3).label == "DownBox", s"frame 3 is '${frames(3).label}'")
    assert(frames.forall(f => f.w > 0 && f.h == 75), "a frame wasn't laid out")
