package rs

import fltk.*
import harness.Find

/** Checks [[CustomPopup]] from outside: the red bordered frame to right
  * click, and no popup shown until then.
  */
object CustomPopupCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/custom_popup.rs")
  def run(): Unit = _root_.rs.CustomPopup.main(Array.empty)

  override def selfTest(): Unit =
    val frame = Find.labelled[Frame]("Right click me!")
    assert(frame.box == BoxType.BorderFrame && frame.color == Color.Red, s"frame box ${frame.box.name}, color ${frame.color.name}")
    assert((frame.w, frame.h) == (200, 100), s"frame ${frame.w}x${frame.h}")
    assert(App.windows.size == 1, "popup shown without a click")
    // Not checked: the right click opening the popup (the frame's Push handler
    // reads the mouse button), the picks it prints and Esc printing an empty
    // line: cfltk can't set event data, and the hidden popup can't be found.
