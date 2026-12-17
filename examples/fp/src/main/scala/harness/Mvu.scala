package harness

import cats.effect.{FiberIO, IO, Outcome, Resource}
import fs2.Stream
import fs2.concurrent.SignallingRef

/** Model / update / view, the Elm architecture, as a small fs2 loop:
  *
  *   messages --> update(model, msg) (pure) --> view(previous, model) (IO)
  *
  * `view` gets the previous model too, so it can touch only what changed: an
  * Elm-style view over stateful widgets must not write back what the user is
  * typing (a value it wrote back would be one keystroke behind).
  *
  * Messages are handled one at a time, and each one is drawn before the next
  * (no states are skipped), so tests can wait for "message n is on screen".
  */
final class Mvu[M] private (state: SignallingRef[IO, (M, Long)], fiber: FiberIO[Unit]):
  def model: IO[M] = state.get.map(_._1)

  /** Fails with the loop's error if it fails; never completes otherwise. */
  def failed: IO[Nothing] = fiber.join.flatMap {
    case Outcome.Errored(e) => IO.raiseError(e)
    case _                  => IO.never
  }

  /** Runs `action`, which must produce exactly one message, and waits until
    * that message has been handled and drawn. Returns the new model.
    */
  def after(action: IO[Unit]): IO[M] =
    state.get.flatMap { (_, n) =>
      action >> IO.race(state.waitUntil(_._2 > n), failed) >> model
    }

object Mvu:
  def apply[M, Msg](init: M, messages: Stream[IO, Msg])(update: (M, Msg) => M)(
      view: (Option[M], M) => IO[Unit]
  ): Resource[IO, Mvu[M]] =
    for
      state <- Resource.eval(SignallingRef[IO].of((init, 0L)))
      loop = view(None, init) >> messages
               .evalScan(init) { (m, msg) =>
                 val next = update(m, msg)
                 view(Some(m), next) >> state.update((_, n) => (next, n + 1)).as(next)
               }
               .compile
               .drain
      fiber <- Resource.make(loop.start)(_.cancel)
    yield new Mvu(state, fiber)
