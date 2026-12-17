// Ported from go-fltk `examples/timeout/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/timeout/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/upstream/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/go/Timeout.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package go

import cats.effect.{IO, Ref, Resource}
import fs2.Stream
import scala.concurrent.duration.*

import fltk.effect.*
import harness.Check

/** go-fltk examples/timeout (MIT, Piotr Wieczorek): a button starts a timer
  * that keeps ticking. Each click starts another tick stream, as in Go; they
  * run concurrently (`parJoinUnbounded`) and stop with the UI.
  *
  * Deviation (as in the core version): the period is a setting (2s upstream)
  * so the smoke test can see several ticks.
  */
object Timeout extends harness.FpExample:
  def name    = "go/timeout"
  def mirrors = Some("examples/upstream/src/main/scala/go/Timeout.scala")

  final case class Ui(win: Window, btn: Button, period: Ref[IO, FiniteDuration], ticks: Ref[IO, Int], logic: IO[Nothing])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      period <- Resource.eval(Ref[IO].of(2.seconds))
      ticks  <- Resource.eval(Ref[IO].of(0))
      win    <- gui.window(400, 300, "")
      btn    <- win.button(2, 2, 60, 30, "Test")
      _      <- Resource.eval(win.show)
      clicks <- btn.subscribeCallbacks(_ => ())
      // a chain like FLTK's repeat_timeout: each tick waits one period from the
      // previous deadline (fixedRate keeps the cadence)
      tick    = IO.println("test") >> ticks.update(_ + 1)
      logic  <- harness.Logic(
                  clicks
                    .evalMap(_ => period.get)
                    .map(p => Stream.fixedRate[IO](p).evalMap(_ => tick))
                    .parJoinUnbounded
                    .compile
                    .drain
                )
    yield Ui(win, btn, period, ticks, logic)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.logic).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    val p = 100.millis
    // the core version checks in finalCheck, at the smoke deadline; here the
    // test waits a while itself
    for
      _       <- period.set(p)
      started <- IO.monotonic
      _       <- btn.click
      _       <- IO.sleep(500.millis)
      now     <- IO.monotonic
      n       <- ticks.get
      // One tick per 0.1s since the click; never more than that; a loaded
      // machine may deliver fewer, but not half as many.
      expected = ((now - started) / p).toInt
      _       <- Check(n <= expected + 1 && n >= expected / 2 && n >= 3, s"$n ticks, expected about $expected")
    yield ()
