package harness

import cats.effect.{FiberIO, IO, Outcome, Resource}
import fs2.Stream
import fs2.concurrent.SignallingRef

/** [[Mvu]] for programs whose reactions are effects (files, dialogs, GUI
  * edits that are not a view of the state): `step(state, msg)` is an `IO`
  * giving the next state. Messages are handled one at a time, in order.
  */
final class Loop[S] private (st: SignallingRef[IO, (S, Long)], fiber: FiberIO[Unit]):
  def state: IO[S] = st.get.map(_._1)

  /** Fails with the loop's error if it fails; never completes otherwise. */
  def failed: IO[Nothing] = fiber.join.flatMap {
    case Outcome.Errored(e) => IO.raiseError(e)
    case _                  => IO.never
  }

  /** Runs `action`, which must produce exactly one message, and waits until
    * it has been handled. Returns the new state.
    */
  def after(action: IO[Unit]): IO[S] =
    st.get.flatMap { (_, n) =>
      action >> IO.race(st.waitUntil(_._2 > n), failed) >> state
    }

object Loop:
  def apply[S, Msg](init: S, messages: Stream[IO, Msg])(step: (S, Msg) => IO[S]): Resource[IO, Loop[S]] =
    for
      st    <- Resource.eval(SignallingRef[IO].of((init, 0L)))
      loop   = messages.evalScan(init)((s, m) => step(s, m).flatTap(s2 => st.update((_, n) => (s2, n + 1)))).compile.drain
      // Recorded for the smoke report too: an error nobody awaits isn't lost.
      fiber <- Resource.make(loop.handleErrorWith(e => BackgroundErrors.recordAndRethrow(e)).start)(_.cancel)
    yield new Loop(st, fiber)
