package fltktest

import fltk.*
import harness.Find

/** Checks [[FastSlow]] from outside. With no button pushed (as on release),
  * the control's callback sets both other sliders. During a drag only the
  * fast one follows, but a check can't be dragging: cfltk can read
  * `Fl::pushed()` but not set it. The two output sliders take no events and
  * no focus (`set_output()`, emulated).
  */
object FastSlowCheck extends harness.Example:
  def source = harness.Source.fltk("test/fast_slow.fl")
  def run(): Unit = _root_.fltktest.FastSlow.main(Array.empty)

  override def selfTest(): Unit =
    val List(control, fast, slow) = Find.all[Slider]: @unchecked
    assert(List(control, fast, slow).map(_.label) == List("move\nthis", "fast\nredraw", "slow\nredraw"), "labels")
    assert(control.when == (CallbackTrigger.Changed | CallbackTrigger.Release | CallbackTrigger.NotChanged), "when")
    assert(App.pushed.isEmpty, "a widget is pushed")
    control.value = 0.25
    control.doCallback()
    assert(fast.value == 0.25 && slow.value == 0.25, s"after a release: ${fast.value}, ${slow.value}")
    // Output only: events are taken and ignored, and focus is refused.
    assert(fast.handleEvent(Event.Push) && fast.handleEvent(Event.Drag) && fast.value == 0.25, "the fast slider moved")
    assert(!fast.takeFocus() && !slow.takeFocus(), "an output slider took the focus")
    control.value = 0.6
    control.doCallback()
