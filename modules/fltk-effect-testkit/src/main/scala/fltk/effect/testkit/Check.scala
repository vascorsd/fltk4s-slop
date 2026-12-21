package fltk.effect.testkit

import cats.effect.IO
import scala.concurrent.duration.*

/** Assertions for UI tests, as `IO`s: a failed one raises `AssertionError`. */
object Check:
  /** Fails with `msg` unless `cond`. */
  def apply(cond: Boolean, msg: => String = "check failed"): IO[Unit] =
    IO.raiseUnless(cond)(AssertionError(msg))

  /** Runs `check` until it passes (another fiber, a timer or the GUI thread
    * gets there in its own time), every 10 ms, for at most `within`; then
    * fails with its last error. Only `AssertionError`s are retried: any
    * other error fails at once.
    */
  def eventually[A](check: IO[A], within: FiniteDuration = 10.seconds): IO[A] =
    def go(deadline: FiniteDuration): IO[A] =
      check.handleErrorWith {
        case e: AssertionError =>
          IO.monotonic.flatMap(now => if now > deadline then IO.raiseError(e) else IO.sleep(10.millis) >> go(deadline))
        case e => IO.raiseError(e)
      }
    IO.monotonic.flatMap(now => go(now + within))
