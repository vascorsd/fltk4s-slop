package zfltk

import fltk.*
import harness.Find

/** Checks [[ThreadAwake]] from outside: after a click, the worker's updates
  * reach the label by the deadline: its count has moved on, and its colour
  * is stepped.
  */
object ThreadAwakeCheck extends harness.Example:
  def source = harness.Source.zfltk("examples/threadawake.zig")
  def run(): Unit = _root_.zfltk.ThreadAwake.main(Array.empty)

  override def selfTest(): Unit = Find.labelled[Button]("Start threading!").doCallback()

  override def finalCheck(): Unit =
    val mybox = Find.all[Frame].head
    // the label shows the number of the update, one every 10 ms
    assert(mybox.label.startsWith("Hello!\n") && mybox.label.drop(7).toIntOption.exists(_ >= 10), mybox.label)
    assert(mybox.labelColor.isRgb, "label color not stepped")
