// Ported from go-fltk `examples/7GUIs/timer/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/7GUIs/timer/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/upstream/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package sevenguis

import fltk.*

/** 7GUIs task 4, Timer (go-fltk examples/7GUIs/timer, MIT): a ticker thread
  * updates a progress bar through `App.awakeCallback`; a slider sets the
  * duration. (go-fltk calls `fltk.Lock()` first; here App's awake queue
  * needs no lock, and calling `Fl_lock` on the GUI thread would starve
  * worker threads.)
  *
  * Deviation: the elapsed time adds up the time between ticks and stops at
  * the duration, so raising the duration resumes it from there, as 7GUIs
  * asks. go-fltk shows the time since Reset, which jumps ahead then.
  */
object Timer extends harness.Example:
  def source = harness.Source.goFltk("examples/7GUIs/timer/main.go")

  val Height = 25; val Padding = 10; val Width = 180; val LabelWidth = 110
  val DurationDefault = 15.0; val DurationMaximum = 30.0

  @volatile private var stop      = false
  // GUI thread only: when the last tick was taken, and the elapsed seconds
  private var lastTick            = System.nanoTime()
  private var elapsedTime         = 0.0
  private var elapsed: Progress   = null
  private var elapsedLabel: Frame = null
  private var slider: Slider      = null
  private var resetBtn: Button    = null
  private var ticks               = 0

  def run(): Unit =
    App.setScheme(Scheme.Gtk)
    val win = Window(LabelWidth + Width + Padding * 2, Height * 4 + Padding * 5, "Timer")
    val col = Flex(Padding, Padding, win.w - Padding * 2, win.h - Padding * 2).column()
    col.setPad(Padding)

    // go-fltk's NewFlex keeps FLTK's gap 0; ours starts with Rust's 5 px.
    var row = Flex(0, 0, 0, 0).row()
    row.pad = 0
    var label = Frame(0, 0, 0, 0, "Elapsed Time:").withAlign(Align.Inside | Align.Left)
    row.fixed(label, LabelWidth)
    elapsed = Progress(0, 0, 0, 0)
    elapsed.selectionColor = Color.Blue
    elapsed.maximum = DurationDefault
    row.end()

    elapsedLabel = Frame(0, 0, 0, 0, "0.0s").withAlign(Align.Inside | Align.Left)

    row = Flex(0, 0, 0, 0).row()
    row.pad = 0
    label = Frame(0, 0, 0, 0, "Duration:").withAlign(Align.Inside | Align.Left)
    row.fixed(label, LabelWidth)
    slider = Slider(0, 0, 0, 0).withType(SliderType.Horizontal.code)
    slider.value = DurationDefault
    slider.maximum = DurationMaximum
    slider.setCallback(s => elapsed.maximum = s.value)
    row.end()

    resetBtn = Button(0, 0, 0, 0, "Reset")
    resetBtn.setCallback { _ => elapsedTime = 0.0; elapsed.value = 0.0 }

    val ticker = Thread { () =>
      while !stop do
        Thread.sleep(100)
        val t = System.nanoTime()
        App.awakeCallback {
          tick((t - lastTick) / 1e9)
          lastTick = t
          ticks += 1
        }
    }
    ticker.setDaemon(true)
    ticker.start()

    col.end()
    win.end()
    win.show()
    App.run()
    stop = true

  /** A tick `dt` seconds after the previous one: the elapsed time grows up to
    * the duration and stays there. GUI thread.
    */
  private def tick(dt: Double): Unit =
    if elapsedTime < slider.value then
      elapsedTime = math.min(slider.value, elapsedTime + dt)
      elapsed.value = elapsedTime
      elapsedLabel.label = f"$elapsedTime%.1fs"

  override def selfTest(): Unit =
    slider.value = 0.6
    slider.doCallback()
    assert(math.abs(elapsed.maximum - 0.6) < 1e-6, s"max ${elapsed.maximum}") // Fl_Progress stores floats
    // the elapsed time stops at the duration, and resumes from there when the
    // duration is raised (no real tick runs during selfTest)
    elapsedTime = 0.5
    tick(0.3)
    tick(0.1)
    assert(elapsedTime == 0.6, s"elapsed $elapsedTime at the duration")
    slider.value = 1.0
    slider.doCallback()
    tick(0.1)
    assert(math.abs(elapsedTime - 0.7) < 1e-9, s"elapsed $elapsedTime after raising the duration")
    slider.value = 0.6
    slider.doCallback()
    resetBtn.doCallback()
    assert(elapsed.x == Padding + LabelWidth && slider.x == Padding + LabelWidth, s"rows gap: bar x=${elapsed.x}, slider x=${slider.x}")

  // Reset ran ~0.7s ago with a 0.6s duration: the bar filled up and stopped.
  override def finalCheck(): Unit =
    assert(ticks >= 3, s"only $ticks ticks arrived")
    assert(elapsedTime == 0.6 && math.abs(elapsed.value - 0.6) < 1e-6, s"elapsed $elapsedTime, bar ${elapsed.value}")
    assert(elapsedLabel.label.endsWith("s"), elapsedLabel.label)
