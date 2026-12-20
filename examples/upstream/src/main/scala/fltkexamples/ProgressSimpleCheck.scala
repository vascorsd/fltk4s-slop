package fltkexamples

import fltk.*
import harness.Find

/** Checks [[ProgressSimple]] from outside: pressing the button runs the
  * loop, whose `App.check()` also runs a timer of the check's every 20 ms.
  * There it sees the button inactive and a bar in the window counting up,
  * its label the percentage; after the loop, the bar is gone and the button
  * active again.
  */
object ProgressSimpleCheck extends harness.Example:
  def source = harness.Source.fltk("examples/progress-simple.cxx")
  def run(): Unit = _root_.fltkexamples.ProgressSimple.main(Array.empty)

  private case class Sample(buttonActive: Boolean, children: Int, label: String, value: Double)

  // The loop calls App.check(), so the smoke driver's deadline may pass (and
  // hide the window) while it runs: the checks don't depend on that.
  override def selfTest(): Unit =
    val win  = Find.window
    val butt = Find.labelled[Button]("Press")
    var samples = Vector.empty[Sample]
    val sampler = App.addTimeout(0.02) { t =>
      val bar = (0 until win.childCount).flatMap(win.child).collectFirst { case p: Progress => p }
      bar.foreach(p => samples :+= Sample(butt.active, win.childCount, p.label, p.value))
      t.repeat(0.02)
    }
    butt.doCallback()
    sampler.cancel()
    assert(samples.size >= 10, s"${samples.size} samples during the loop")
    assert(samples.forall(s => !s.buttonActive && s.children == 2), s"during the loop: ${samples.find(s => s.buttonActive || s.children != 2)}")
    val values = samples.map(_.value)
    assert(values.zip(values.tail).forall(_ < _), s"values not increasing: ${values.mkString(" ")}")
    // each sample in the last 10% of a loop of 500 1 ms steps, the first in the first 10%
    assert(values.head <= 0.1 && values.last >= 0.9 && values.last <= 1.0, s"values from ${values.head} to ${values.last}")
    // the label is the percentage (Fl_Progress stores the value as a float)
    for s <- samples do
      val pct = s.value * 100
      assert(s.label.endsWith("%") && s.label.dropRight(1).toIntOption.exists(n => n <= pct + 1e-3 && n > pct - 1.001),
        s"label '${s.label}' at ${s.value}")
    assert(butt.active && win.childCount == 1, s"after: button active ${butt.active}, children ${win.childCount}")
