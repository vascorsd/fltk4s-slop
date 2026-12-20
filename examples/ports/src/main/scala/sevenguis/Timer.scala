// Ported from go-fltk `examples/7GUIs/timer/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/7GUIs/timer/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/ports/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package sevenguis

import java.util.concurrent.atomic.AtomicBoolean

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
object Timer:
  val Height = 25; val Padding = 10; val Width = 180; val LabelWidth = 110
  val DurationDefault = 15.0; val DurationMaximum = 30.0

  def main(args: Array[String]): Unit =
    App.setScheme(Scheme.Gtk)
    val win = Window(LabelWidth + Width + Padding * 2, Height * 4 + Padding * 5, "Timer")
    val col = Flex(Padding, Padding, win.w - Padding * 2, win.h - Padding * 2).column()
    col.setPad(Padding)

    // go-fltk's NewFlex keeps FLTK's gap 0; ours starts with Rust's 5 px.
    var row = Flex(0, 0, 0, 0).row()
    row.pad = 0
    var label = Frame(0, 0, 0, 0, "Elapsed Time:").withAlign(Align.Inside | Align.Left)
    row.fixed(label, LabelWidth)
    val elapsed = Progress(0, 0, 0, 0)
    elapsed.selectionColor = Color.Blue
    elapsed.maximum = DurationDefault
    row.end()

    val elapsedLabel = Frame(0, 0, 0, 0, "0.0s").withAlign(Align.Inside | Align.Left)

    row = Flex(0, 0, 0, 0).row()
    row.pad = 0
    label = Frame(0, 0, 0, 0, "Duration:").withAlign(Align.Inside | Align.Left)
    row.fixed(label, LabelWidth)
    val slider = Slider(0, 0, 0, 0).withType(SliderType.Horizontal.code)
    slider.value = DurationDefault
    slider.maximum = DurationMaximum
    slider.setCallback(s => elapsed.maximum = s.value)
    row.end()

    // GUI thread only: when the last tick was taken, and the elapsed seconds
    var lastTick    = System.nanoTime()
    var elapsedTime = 0.0
    def show(): Unit =
      elapsed.value = elapsedTime
      elapsedLabel.label = f"$elapsedTime%.1fs"

    val resetBtn = Button(0, 0, 0, 0, "Reset")
    resetBtn.setCallback { _ => elapsedTime = 0.0; show() }

    val stop = AtomicBoolean(false)
    val ticker = Thread { () =>
      while !stop.get do
        Thread.sleep(100)
        val t = System.nanoTime()
        App.awakeCallback {
          // The elapsed time grows up to the duration and stays there.
          if elapsedTime < slider.value then
            elapsedTime = math.min(slider.value, elapsedTime + (t - lastTick) / 1e9)
            show()
          lastTick = t
        }
    }
    ticker.setDaemon(true)
    ticker.start()

    col.end()
    win.end()
    win.show()
    App.run()
    stop.set(true)
