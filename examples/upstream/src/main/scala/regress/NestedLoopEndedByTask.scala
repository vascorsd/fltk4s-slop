package regress

import fltk.*

/** A nested event loop (a modal dialog) ended by a task (`App.execute`, which is how `gui.exec`
  * runs) could stay "open" forever: inside a nested loop the task ran from
  * FLTK's check callback, which comes before FLTK's sleep in `Fl::wait`, so
  * the dialog's loop only looked at `shown()` again after an event that never
  * came. Tasks now run from an FLTK awake callback, after which `Fl::wait`
  * returns. Found by the fp fltktest/message hanging on its last dialog
  * (intermittently).
  */
object NestedLoopEndedByTask extends harness.Example:
  def source = harness.Source.regression(
    "a nested loop ended by an App.execute task returns without another event",
    harness.Ref("Fl_Darwin_System_Driver::wait: checks, then sleep", harness.Project.Fltk.url("src/Fl_cocoa.mm")),
  )

  private var win: Window = null
  override def minSmokeSeconds = 20.0

  def run(): Unit =
    win = Window(240, 60, "nested loop ended by a task")
    win.end()
    win.show()
    App.run()

  private var results = List.empty[String] // problems found, per round
  private var rounds  = 0

  // The nested loop runs inside a queued task, as fltk-effect's gui.modal
  // does (the harness's selfTest is a raw C timer, outside the library).
  override def selfTest(): Unit = App.execute(() => test())

  // A nested loop that waits on a plain flag, not a window: hiding a window
  // makes Cocoa send events that happen to wake the loop, which hid the bug
  // in a dialog-based version of this test. Same loop as fl_alert's
  // `while (shown()) Fl::wait();`.
  private def test(): Unit =
    for round <- 1 to 5 do
      var done    = false
      var doneAt  = 0L
      var rescued = false
      // If nothing wakes the loop, this timer does (and the test fails).
      val rescue = App.addTimeout(3.0) { _ => rescued = true }
      val worker = Thread { () =>
        Thread.sleep(150)
        App.execute { () => done = true; doneAt = System.nanoTime() }
      }
      worker.start()
      while !done && !rescued do fltk.sys.fl.Fl_wait_for(1e20)
      val returnedAt = System.nanoTime()
      rescue.cancel()
      worker.join()
      rounds += 1
      if rescued && !done then results :+= s"round $round: the task never ran"
      else if returnedAt - doneAt > 500_000_000L then
        results :+= s"round $round: the loop returned ${(returnedAt - doneAt) / 1000000} ms after the task ended it"
    win.hide()

  override def finalCheck(): Unit =
    assert(rounds == 5, s"only $rounds rounds ran")
    assert(results.isEmpty, results.mkString("; "))
