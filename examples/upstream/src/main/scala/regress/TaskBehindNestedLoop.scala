package regress

import fltk.*

/** A task queued right behind one that runs a nested event loop (a modal
  * dialog: `gui.modal`, or a task that waits for another) didn't run until the
  * nested loop ended, or something else woke it. One wake-up serves a batch: a
  * task queued while one was posted relies on the drain it posted, and that
  * drain was inside the first task's nested loop, which slept. If that second
  * task was the one ending the loop, the loop waited for the next event. Each
  * drain now posts a wake-up before it runs a task while others wait.
  * Found by `examples/stress` on Linux (phase 3: no round trip in the nested
  * loop) and by `regress/effect_dialog_cancel` hanging while the drain changed.
  */
object TaskBehindNestedLoop extends harness.Example:
  def source = harness.Source.regression(
    "a task queued behind one running a nested loop runs inside that loop",
    harness.Ref("FLTK runs awake callbacks from the wait (nested ones too)", harness.Project.Fltk.url("src/drivers/Posix/Fl_Posix_System_Driver.cxx#L384-L392")),
  )

  private var win: Window = null
  override def minSmokeSeconds = 8.0 // three rounds of at most 2 s

  def run(): Unit =
    win = Window(240, 60, "task behind a nested loop")
    win.end()
    win.show()
    App.run()

  private var results = List.empty[String] // problems found, per round
  private var rounds  = 0

  // selfTest is a raw C timer, outside any drain: both tasks are queued before
  // a drain runs, the second while the first one's wake-up is pending.
  override def selfTest(): Unit = round(1)

  private def round(n: Int): Unit =
    var done = false
    App.execute { () =>
      // Short waits up to a deadline, not a rescue timer: on macOS a timer
      // only wakes the wait, and its callback runs in the next one, which
      // sleeps until an event (FINDINGS 1.10). A queued task nothing drains
      // stays queued either way.
      val t0 = System.nanoTime()
      while !done && System.nanoTime() - t0 < 2_000_000_000L do fltk.sys.fl.Fl_wait_for(0.05)
      rounds += 1
      val took = (System.nanoTime() - t0) / 1_000_000
      if !done then results :+= s"round $n: the task behind the nested loop never ran in it (2 s)"
      else if took > 500 then results :+= s"round $n: the task behind the nested loop ran after $took ms"
      if n < 3 then App.execute(() => round(n + 1)) else win.hide()
    }
    App.execute(() => done = true)

  override def finalCheck(): Unit =
    assert(rounds == 3, s"only $rounds rounds ran (${results.mkString("; ")})")
    assert(results.isEmpty, results.mkString("; "))
