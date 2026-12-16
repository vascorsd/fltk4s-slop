package go

import fltk.*

/** go-fltk examples/timeout (MIT, Piotr Wieczorek): a button starts a timeout
  * that re-arms itself (FLTK's `repeat_timeout`).
  *
  * Deviation: the period is a field (2s upstream) so the smoke test can see
  * several ticks; each click starts another repeating chain, as in Go.
  */
object Timeout extends harness.Example:
  def source = "go-fltk/examples/timeout/main.go"

  @volatile var period = 2.0
  private var ticks    = 0
  private var btn: Button = null

  private def timeoutCb(t: fltk.Timeout): Unit =
    println("test")
    ticks += 1
    t.repeat(period)

  def run(): Unit =
    val win = Window(400, 300, "")
    btn = Button(2, 2, 60, 30, "Test")
    btn.setCallback(_ => App.addTimeout(period)(timeoutCb))
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    period = 0.1
    btn.doCallback()

  // ~0.7s at 0.1s per tick, re-armed from the callback each time.
  override def finalCheck(): Unit =
    assert(ticks >= 4 && ticks <= 9, s"$ticks ticks")
