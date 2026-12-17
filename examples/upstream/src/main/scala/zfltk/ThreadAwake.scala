// Ported from zfltk `examples/threadawake.zig`
//   https://github.com/MoAlyousef/zfltk/blob/e73965b6ea4bfc41b8f216d3653358569eef4a52/examples/threadawake.zig
//   Copyright (c) 2021 Mohammed Alyousef. MIT: examples/upstream/licenses/zfltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package zfltk

import fltk.*

/** zfltk examples/threadawake.zig (MIT, Mohammed Alyousef): a worker thread
  * animates a label every 10ms.
  *
  * Deviation: the Zig version changes the widget from the worker and then
  * calls `app.awake()`. Here widgets belong to the GUI thread (touching them
  * elsewhere throws), so the worker hands each update to `App.awakeCallback`.
  */
object ThreadAwake extends harness.Example:
  def source = harness.Source.zfltk("examples/threadawake.zig")

  @volatile private var count = 0
  @volatile private var applied = 0
  private var but: Button = null
  private var mybox: Frame = null

  private def threadFunc(box: Frame): Unit =
    var lighten = true
    while true do
      Thread.sleep(10)
      val n = count
      App.awakeCallback {
        box.label = s"Hello!\n$n"
        val col = box.labelColor
        if col.toRgb == (255, 255, 255) then lighten = false
        else if col.toRgb == (0, 0, 0) then lighten = true
        // Like zfltk's lighten(4)/darken(4): step the RGB components.
        val (r, g, b) = col.toRgb
        val d = if lighten then 4 else -4
        def c(v: Int) = math.max(0, math.min(255, v + d))
        box.labelColor = Color.rgb(c(r), c(g), c(b))
        applied += 1
      }
      count += 1

  def run(): Unit =
    App.setScheme(Scheme.Oxy)
    val win = Window(400, 300, "Thread awake")
    but = Button(120, 220, 160, 40, "Start threading!")
    but.visibleFocus = false
    mybox = Frame(10, 10, 380, 180, "Hello!\n ")
    but.setCallback { _ =>
      val t = Thread(() => threadFunc(mybox))
      t.setDaemon(true)
      t.start()
    }
    mybox.labelSize = 48
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit = but.doCallback()

  override def finalCheck(): Unit =
    assert(applied >= 10, s"only $applied updates applied")
    assert(mybox.label.startsWith("Hello!\n") && mybox.label.drop(7).toInt > 0, mybox.label)
    assert(mybox.labelColor.isRgb, "label color not stepped")
