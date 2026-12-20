// Ported from go-fltk `examples/timeout/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/timeout/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/ports/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package go

import fltk.*

/** go-fltk examples/timeout (MIT, Piotr Wieczorek): a button starts a timeout
  * that re-arms itself (FLTK's `repeat_timeout`) every 2 seconds and prints
  * "test"; each click starts another repeating chain, as in Go.
  */
object Timeout:
  val Period = 2.0

  private def timeoutCb(t: fltk.Timeout): Unit =
    println("test")
    t.repeat(Period)

  def main(args: Array[String]): Unit =
    val win = Window(400, 300, "")
    val btn = Button(2, 2, 60, 30, "Test")
    btn.setCallback(_ => App.addTimeout(Period)(timeoutCb))
    win.end()
    win.show()
    App.run()
