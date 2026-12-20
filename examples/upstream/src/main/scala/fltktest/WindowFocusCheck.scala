package fltktest

import fltk.*
import harness.Find

/** Checks [[WindowFocus]] from outside: typing in the input pops the
  * second window up beside the first, and the keyboard focus is on the
  * input right after.
  */
object WindowFocusCheck extends harness.Example:
  def source = harness.Source.fltk("test/windowfocus.cxx")
  def run(): Unit = _root_.fltktest.WindowFocus.main(Array.empty)

  override def selfTest(): Unit =
    val win1   = Find.labelled[DoubleWindow]("show() focus test")
    val input1 = Find.all[Input].head
    assert(!App.windows.exists(_.label == "window2"), "window2 is up before any typing")
    // type a character: the input's callback (FL_WHEN_CHANGED) pops window2 up
    input1.value = "a"
    input1.doCallback()
    val win2 = Find.labelled[DoubleWindow]("window2") // shown windows only
    assert(win2.shown && win2.visible, "typing didn't pop window2 up")
    assert(win2.x == win1.x + win1.w && win2.y == win1.y, s"window2 at ${win2.x},${win2.y}, window1 ${win1.x},${win1.y} ${win1.w}")
    // the focus is on the input right after popup(): this shows only that its
    // take_focus() still works once window2 is shown. Whether the focus stays
    // there once the window system activates window2 depends on this app
    // being the active one, so that isn't checked.
    assert(App.focus.exists(_.widgetPtr == input1.widgetPtr), s"focus on ${App.focus} after the popup")
