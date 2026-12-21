package fltktest

import fltk.*
import harness.Find

/** Checks [[Resize]] from outside: each arrow moves the window 50 pixels
  * its way, grow and shrink change its size by 20, each once per click.
  */
object ResizeCheck extends harness.Example:
  def source = harness.Source.fltk("test/resize.fl")
  def run(): Unit = _root_.fltktest.Resize.main(Array.empty)

  /** Waits for the window to get to `want` (x, y, w, h): the window system
    * may apply a move a moment later.
    */
  private def settle(win: WindowExt, want: (Int, Int, Int, Int)): Unit =
    var n = 0
    while (win.x, win.y, win.w, win.h) != want && n < 100 do
      App.waitFor(0.02)
      n += 1
    assert((win.x, win.y, win.w, win.h) == want, s"window at ${(win.x, win.y, win.w, win.h)}, wanted $want")

  override def selfTest(): Unit =
    val win = Find.window
    def press(label: String) = Find.labelled[Button](label).doCallback()
    // Away from the screen's edges, so moves aren't clamped.
    win.setPos(300, 300)
    settle(win, (300, 300, 366, 261))
    for (label, dx, dy) <- List(("@->", 50, 0), ("@2->", 0, 50), ("@<-", -50, 0), ("@8->", 0, -50)) do
      val (x, y) = (win.x, win.y)
      press(label)
      settle(win, (x + dx, y + dy, 366, 261))
    press("grow")
    settle(win, (300, 300, 386, 281))
    press("shrink")
    press("shrink")
    settle(win, (300, 300, 346, 241))
    press("grow")
    settle(win, (300, 300, 366, 261))
