package sevenguis

import fltk.*
import harness.Find

/** Checks [[Timer]] from outside, with its real 0.1 s ticks: the elapsed
  * time stops at the duration, and resumes from there (not from the time
  * since Reset) when the duration is raised.
  */
object TimerCheck extends harness.Example:
  def source = harness.Source.goFltk("examples/7GUIs/timer/main.go")
  def run(): Unit = _root_.sevenguis.Timer.main(Array.empty)
  override def minSmokeSeconds = 2.5

  private var bar: Progress = null
  private var label: Frame  = null
  private var problems      = List.empty[String]

  override def selfTest(): Unit =
    bar = Find.all[Progress].head
    label = Find.all[Frame](1) // after "Elapsed Time:"
    val slider = Find.all[Slider].head
    def duration(d: Double): Unit = { slider.value = d; slider.doCallback() }
    duration(0.3)
    assert(math.abs(bar.maximum - 0.3) < 1e-6, s"max ${bar.maximum}") // Fl_Progress stores floats
    Find.labelled[Button]("Reset").doCallback()
    assert(bar.value == 0 && label.label == "0.0s", s"after Reset: ${bar.value} '${label.label}'")
    App.addTimeout(0.7) { _ =>
      if math.abs(bar.value - 0.3) > 1e-6 then problems ::= s"didn't stop at 0.3 s: ${bar.value}"
      duration(0.6)
    }
    // ~0.15 s after raising it: from 0.3 plus a tick or two, not 0.85 s since Reset
    App.addTimeout(0.85) { _ =>
      if bar.value < 0.35 || bar.value > 0.55 then problems ::= s"didn't resume from 0.3 s: ${bar.value}"
    }
    // the screenshot: a full bar at 0.6 s
    App.addTimeout(1.6)(_ => if math.abs(bar.value - 0.6) > 1e-6 then problems ::= s"didn't stop at 0.6 s: ${bar.value}")

  override def finalCheck(): Unit =
    assert(problems.isEmpty, problems.reverse.mkString("; "))
    assert(label.label == "0.6s", label.label)
