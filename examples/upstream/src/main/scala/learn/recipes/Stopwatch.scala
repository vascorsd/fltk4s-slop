package learn.recipes

import fltk.*
import harness.Find

/** A stopwatch: a repeating timer refreshes the display from the clock while
  * it runs, and Stop cancels the timer. The check starts it, stops it about
  * 0.8 s later, checks that the display then stays put and that no timer is
  * left, and resets it, so the screenshot shows 0:00.0.
  */
object Stopwatch extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/Stopwatch.scala",
    "I want a stopwatch: something that updates on a timer",
    harness.Ref("iced stopwatch example", "https://github.com/iced-rs/iced/tree/master/examples/stopwatch"),
  )
  def run(): Unit = _root_.recipes.Stopwatch.main(Array.empty)

  override def minSmokeSeconds = 2.0
  private var stoppedAt = ""

  private def display   = Find.all[Frame].head
  private def startStop = Find.all[Button].head
  private def seconds(shown: String) = // "m:ss.t"
    val Array(m, s) = shown.split(':'): @unchecked
    m.toInt * 60 + s.toDouble

  override def selfTest(): Unit =
    assert(display.label == "0:00.0" && startStop.label == "Start", s"${display.label} / ${startStop.label}")
    startStop.doCallback()
    assert(startStop.label == "Stop", startStop.label)
    assert(App.pendingTimeouts == 1, s"${App.pendingTimeouts} timers while running")
    App.addTimeout(0.8) { _ =>
      val running = seconds(display.label)
      assert(running >= 0.5 && running <= 2.0, s"${display.label} after 0.8 s")
      startStop.doCallback()
      assert(startStop.label == "Start", startStop.label)
      stoppedAt = display.label
      assert(seconds(stoppedAt) >= running, s"stopped at $stoppedAt, was $running")
    }

  override def finalCheck(): Unit =
    assert(stoppedAt.nonEmpty, "never stopped")
    assert(display.label == stoppedAt, s"the display moved after Stop: $stoppedAt, then ${display.label}")
    assert(App.pendingTimeouts == 0, s"${App.pendingTimeouts} timers left after Stop")
    Find.labelled[Button]("Reset").doCallback()
    assert(display.label == "0:00.0", s"after Reset: ${display.label}")
