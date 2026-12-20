// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** A stopwatch: Start/Stop and Reset. A repeating timer refreshes the
  * display ten times a second while it runs; the time shown comes from the
  * clock, not from counting the timer's ticks.
  */
object Stopwatch:
  def main(args: Array[String]): Unit =
    val window = Window(260, 140, "Stopwatch")
    val display = Frame(10, 10, 240, 60, "0:00.0")
    display.labelSize = 36
    val startStop = Button(10, 90, 115, 34, "Start")
    val reset     = Button(135, 90, 115, 34, "Reset")
    window.end()

    var ticker: Option[Timeout] = None // the running timer, while the stopwatch runs
    var startedAt = 0L                 // System.nanoTime when last started (or reset while running)
    var before    = 0L                 // nanoseconds counted before that
    def elapsed = before + (if ticker.isDefined then System.nanoTime - startedAt else 0L)
    def show(): Unit =
      val tenths = elapsed / 100_000_000
      display.label = f"${tenths / 600}%d:${tenths / 10 % 60}%02d.${tenths % 10}%d"

    startStop.setCallback { b =>
      ticker match
        case None =>
          startedAt = System.nanoTime
          ticker = Some(App.repeat(0.1)(_ => show()))
          b.label = "Stop"
        case Some(t) =>
          before = elapsed
          t.cancel() // a stopped stopwatch has no timer running
          ticker = None
          b.label = "Start"
          show()
    }
    reset.setCallback { _ =>
      before = 0
      startedAt = System.nanoTime
      show()
    }

    window.show()
    App.run()
