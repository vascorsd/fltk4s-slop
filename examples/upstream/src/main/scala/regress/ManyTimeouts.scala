package regress

import fltk.*

/** Regression: 2000+ timers through one C trampoline. `Fl::remove_timeout(cb,
  * NULL)` removes every timer using `cb`, so each timer needs its own
  * non-NULL data, and the registry must map each firing to the right
  * closure exactly once (research report: timers, "2000+ timers").
  */
object ManyTimeouts extends harness.Example:
  def source = "regression: research report '2000+ timers'"

  private val N = 2500
  private val fired = Array.fill(N)(0)
  private var timers: IndexedSeq[fltk.Timeout] = IndexedSeq.empty

  def run(): Unit =
    val win = Window(300, 100, "timeouts")
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    timers = (0 until N).map(i => App.addTimeout(0.05 + (i % 10) * 0.01)(_ => fired(i) += 1))
    // Cancel every odd one: must not take the even ones with it.
    for i <- 1 until N by 2 do timers(i).cancel()
    assert(timers.indices.forall(i => timers(i).active == (i % 2 == 0)), "cancel touched other timers")

  override def finalCheck(): Unit =
    val evenOk = (0 until N by 2).forall(fired(_) == 1)
    val oddOk  = (1 until N by 2).forall(fired(_) == 0)
    assert(evenOk && oddOk,
      s"fired counts wrong: even ${(0 until N by 2).count(fired(_) == 1)}/${N / 2} once, odd fired ${(1 until N by 2).count(fired(_) > 0)}")
    assert(timers.forall(!_.active), "finished timers still active")
