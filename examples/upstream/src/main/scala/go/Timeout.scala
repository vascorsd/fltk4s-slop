// Ported from go-fltk `examples/timeout/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/timeout/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/upstream/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package go

import fltk.*

/** go-fltk examples/timeout (MIT, Piotr Wieczorek): a button starts a timeout
  * that re-arms itself (FLTK's `repeat_timeout`).
  *
  * Deviation: the period is a field (2s upstream) so the smoke test can see
  * several ticks; each click starts another repeating chain, as in Go.
  */
object Timeout extends harness.Example:
  def source = harness.Source.goFltk("examples/timeout/main.go")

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

  private var started = 0L

  override def selfTest(): Unit =
    period = 0.1
    started = System.nanoTime()
    btn.doCallback()

  // One tick per 0.1s since selfTest. repeat() keeps the cadence, so never
  // more than that; a loaded machine may deliver fewer, but not half as many.
  override def finalCheck(): Unit =
    val expected = ((System.nanoTime() - started) / 1e9 / period).toInt
    assert(ticks <= expected + 1 && ticks >= expected / 2 && ticks >= 3, s"$ticks ticks, expected about $expected")
