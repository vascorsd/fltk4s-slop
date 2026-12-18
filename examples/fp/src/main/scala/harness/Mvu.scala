package harness

import cats.effect.{IO, Resource}
import fs2.Stream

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
final class Mvu[M] private (loop: Loop[M]):
  def model: IO[M] = loop.state

  /** Fails with the loop's error if it fails; never completes otherwise. */
  def failed: IO[Nothing] = loop.failed

  /** Runs `action`, which must produce exactly one message, and waits until
    * that message has been handled and drawn. Returns the new model.
    */
  def after(action: IO[Unit]): IO[M] = loop.after(action)

object Mvu:
  def apply[M, Msg](init: M, messages: Stream[IO, Msg])(update: (M, Msg) => M)(
      view: (Option[M], M) => IO[Unit]
  ): Resource[IO, Mvu[M]] =
    // The first view, then one step per message: update, then view (a [[Loop]]
    // counts a message as handled once its step, including the view, is done).
    Loop(init, Stream.exec(view(None, init)) ++ messages) { (m, msg) =>
      val next = update(m, msg)
      view(Some(m), next).as(next)
    }.map(new Mvu(_))
