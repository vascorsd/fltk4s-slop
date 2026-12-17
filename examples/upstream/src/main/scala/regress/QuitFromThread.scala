package regress

import fltk.*

/** Regression: quitting from another thread. Hiding windows off the main
  * thread ends the process on macOS (lightfast), and a bare flag would leave
  * `Fl::wait` asleep; `App.quit()` must be thread-safe and wake the loop.
  * `run()` itself checks that the loop returned well before the smoke
  * deadline (the smoke driver would otherwise close the windows at ~1s).
  */
object QuitFromThread extends harness.Example:
  def source = harness.Source.regression(
    "quit from another thread",
    harness.Ref("Lightfast: quit from another thread goes through Fl::awake", "https://github.com/lambda-symbolics/lightfast/blob/38df2965/native/api_runtime.cpp#L167-L184"),
    harness.Ref("go-fltk #126: macOS UI off the main thread", "https://github.com/pwiecz/go-fltk/issues/126"),
    harness.Ref("our thread-safe App.quit", "modules/fltk-core/src/main/scala/fltk/App.scala"),
  )

  def run(): Unit =
    val win = Window(300, 100, "quit from thread")
    win.end()
    win.show()
    val askedAt = java.util.concurrent.atomic.AtomicLong(0L)
    val t = Thread { () =>
      Thread.sleep(400) // after the smoke selfTest (0.3s)
      askedAt.set(System.nanoTime())
      App.quit()
    }
    t.setDaemon(true)
    t.start()
    App.run()
    val latencyMs = (System.nanoTime() - askedAt.get) / 1e6
    assert(askedAt.get != 0, "the loop returned before quit was asked")
    assert(latencyMs < 300, f"loop took $latencyMs%.0f ms to notice quit")
    assert(win.shown, "the windows were closed instead (smoke deadline?)")
    win.hide()
