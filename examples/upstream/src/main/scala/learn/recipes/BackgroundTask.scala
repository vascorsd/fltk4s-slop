package learn.recipes

import fltk.*
import harness.Find
import _root_.recipes.BackgroundTask.steps

/** A long task on a worker thread with a progress bar and Cancel. The check
  * starts it, sees the bar move while the GUI's own timers keep firing,
  * cancels it, then lets a second run finish.
  */
object BackgroundTask extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/BackgroundTask.scala",
    "I want a long task that doesn't freeze the window, with a progress bar and Cancel",
    harness.Ref("iced download_progress example", "https://github.com/iced-rs/iced/tree/master/examples/download_progress"),
  )
  def run(): Unit = _root_.recipes.BackgroundTask.main(Array.empty)

  override def minSmokeSeconds = 6.0 // a full run takes 100 x 20 ms, plus the cancelled one
  private var cancelChecked = false

  private def progress = Find.all[Progress].head
  private def status   = Find.all[Frame].head
  private def start    = Find.labelled[Button]("Start")
  private def cancel   = Find.labelled[Button]("Cancel")

  override def selfTest(): Unit =
    assert(status.label == "Press Start." && start.active && !cancel.active, "before starting")
    start.doCallback()
    assert(!start.active && cancel.active && status.label == "Working...", "while working")
    App.addTimeout(0.5) { _ => // a timer: the event loop isn't blocked by the work
      val sofar = progress.value
      assert(sofar > 0 && sofar < steps, s"progress $sofar after 0.5 s")
      cancel.doCallback()
      App.addTimeout(0.3) { _ =>
        val stopped = progress.value.toInt
        assert(status.label == s"Cancelled at $stopped %.", s"${status.label} with the bar at $stopped")
        assert(stopped < steps && start.active && !cancel.active, "after cancelling")
        cancelChecked = true
        start.doCallback() // a full run, for the screenshot
      }
    }

  override def finalCheck(): Unit =
    assert(cancelChecked, "the cancelled run wasn't checked")
    assert(status.label == "Done.", s"not done in time: ${status.label}, bar at ${progress.value}")
    assert(progress.value == steps && progress.label == s"$steps %", s"bar ${progress.value}, '${progress.label}'")
    assert(start.active && !cancel.active, "buttons when done")
