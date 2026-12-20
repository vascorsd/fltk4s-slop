// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import java.util.concurrent.atomic.AtomicBoolean

import fltk.*

/** A long task on a worker thread, so the window stays responsive: the
  * worker reports its progress to a progress bar and checks a flag that the
  * Cancel button sets.
  */
object BackgroundTask:
  val steps = 100 // the work: 100 steps of 20 ms

  def main(args: Array[String]): Unit =
    val window   = Window(360, 130, "Long task")
    val progress = Progress(10, 10, 340, 30)
    progress.maximum = steps
    progress.selectionColor = Color.fromHex(0x4070c0) // the bar's colour
    val status = Frame(10, 45, 340, 30, "Press Start.")
    val start  = Button(150, 85, 95, 30, "Start")
    val cancel = Button(255, 85, 95, 30, "Cancel")
    cancel.deactivate()
    window.end()

    val stop = AtomicBoolean(false) // set on the GUI thread, read by the worker

    start.setCallback { _ =>
      stop.set(false)
      start.deactivate()
      cancel.activate()
      progress.value = 0
      status.label = "Working..."
      Thread { () =>
        var done = 0
        while done < steps && !stop.get do
          Thread.sleep(20) // one step of the slow work
          done += 1
          val n = done
          // Widgets only on the GUI thread: hand the update over.
          App.awakeCallback { progress.value = n; progress.label = s"$n %" }
        val result = if done == steps then "Done." else s"Cancelled at $done %."
        App.awakeCallback { status.label = result; start.activate(); cancel.deactivate() }
      }.start()
    }
    cancel.setCallback(_ => stop.set(true))
    window.setCallback { w => stop.set(true); w.hide() } // closing the window stops the work too

    window.show()
    App.run()
