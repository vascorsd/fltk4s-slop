package fltk.effect

import cats.effect.{FiberIO, IO, Outcome, Resource}
import fs2.{Chunk, Stream}
import fs2.concurrent.SignallingRef

/** A state machine driven by a stream of messages: `step(state, msg)` is an
  * `IO` giving the next state, for programs whose reactions are effects
  * (files, dialogs, widget edits that aren't a view of the state). Messages
  * are handled one at a time, in order, on a fiber that lives as long as the
  * resource. [[Mvu]] is the pure-update special case.
  */
final class Loop[S] private (st: SignallingRef[IO, (S, Long)], fiber: FiberIO[Unit]):
  /** The state after the last message handled. */
  def state: IO[S] = st.get.map(_._1)

  /** How many messages have been handled. */
  def handled: IO[Long] = st.get.map(_._2)

  /** Fails with the loop's error if it fails; never completes otherwise.
    * Race it with what the program waits for, so a failure isn't missed.
    */
  def failed: IO[Nothing] = fiber.join.flatMap {
    case Outcome.Errored(e) => IO.raiseError(e)
    case _                  => IO.never
  }

  /** Runs `action`, which must lead to exactly one message, and waits until
    * that message has been handled. Returns the new state. Fails if the loop
    * fails first.
    */
  def after(action: IO[Unit]): IO[S] =
    st.get.flatMap { (_, n) =>
      action >> IO.race(st.waitUntil(_._2 > n), failed) >> state
    }

object Loop:
  /** Starts the loop. `onError` runs once if the loop fails (a step or the
    * message stream failing), before [[Loop.failed]] fails: a place to log an
    * error that nothing awaits.
    */
  def apply[S, Msg](init: S, messages: Stream[IO, Msg], onError: Throwable => IO[Unit] = _ => IO.unit)(
      step: (S, Msg) => IO[S]
  ): Resource[IO, Loop[S]] =
    weighted(init, messages, (_: Msg) => 1, onError)(step)

  /** A loop over inputs that each count as `weight(input)` messages (a
    * batch of messages counts as its size), so [[Loop.after]] still waits
    * for messages, whatever the batching.
    */
  private[effect] def weighted[S, A](init: S, inputs: Stream[IO, A], weight: A => Int,
      onError: Throwable => IO[Unit])(step: (S, A) => IO[S]): Resource[IO, Loop[S]] =
    for
      st <- Resource.eval(SignallingRef[IO].of((init, 0L)))
      loop = inputs
               .evalScan(init)((s, a) => IO.defer(step(s, a)).flatTap(s2 => st.update((_, n) => (s2, n + weight(a)))))
               .compile.drain
               .handleErrorWith(e => onError(e).attempt >> IO.raiseError(e))
      fiber <- Resource.make(loop.start)(_.cancel)
    yield new Loop(st, fiber)

/** When an [[Mvu]] draws. */
enum Drawing:
  /** Each message is drawn before the next is handled: every state is
    * shown. The default.
    */
  case EveryMessage

  /** The messages already waiting are all handled by `update`, then drawn
    * once. A burst (a drag's moves, a timer that fell behind, a stream of
    * results) costs one view instead of one per message, and the window
    * catches up at once; states in the middle of a burst aren't shown.
    */
  case PerBatch

/** Model / update / view, the Elm architecture, as a small fs2 loop:
  *
  * {{{
  * messages --> update(model, msg): pure --> view(previous, model): IO
  * }}}
  *
  * `view` gets the previous model too (None the first time), so it can touch
  * only what changed. An Elm-style view over stateful widgets must not write
  * back what the user is typing: a value written back would be one keystroke
  * behind, and an `Input` loses its undo and cursor when its value is set.
  *
  * Messages are handled one at a time, and by default each one is drawn
  * before the next (no state is skipped), so a test can wait for "this
  * message is on screen" with [[after]]. With [[Drawing.PerBatch]], the
  * messages already waiting are updated together and drawn once; [[after]]
  * still waits for its message. The first view runs before any message.
  */
final class Mvu[M] private (loop: Loop[M]):
  def model: IO[M] = loop.state

  /** How many messages have been handled (and drawn). */
  def handled: IO[Long] = loop.handled

  /** Fails with the loop's error if it fails; never completes otherwise. */
  def failed: IO[Nothing] = loop.failed

  /** Runs `action`, which must lead to exactly one message, and waits until
    * that message has been handled and drawn. Returns the new model.
    */
  def after(action: IO[Unit]): IO[M] = loop.after(action)

object Mvu:
  /** Model / update / view on the GUI thread: [[SyncMvu]]. `update` gives
    * the next model and the effects to run ([[Cmd]]); `view` is core code,
    * run on the GUI thread right after it. Wire the widgets' callbacks to
    * `dispatch`, in core code.
    */
  def sync[M, Msg](gui: Gui, init: M, onError: Throwable => IO[Unit] = _ => IO.unit)(
      update: (M, Msg) => (M, Cmd[Msg])
  )(view: (Option[M], M) => Unit): Resource[IO, SyncMvu[M, Msg]] =
    SyncMvu(gui, init, onError)(update)(view)

  def apply[M, Msg](init: M, messages: Stream[IO, Msg], onError: Throwable => IO[Unit] = _ => IO.unit,
      drawing: Drawing = Drawing.EveryMessage)(
      update: (M, Msg) => M
  )(view: (Option[M], M) => IO[Unit]): Resource[IO, Mvu[M]] =
    // The first view, then one step per message (or per batch): update, then
    // view. A Loop counts a message once its step, view included, is done.
    // The first view isn't a message: it's a stream effect before them, not
    // counted.
    val first = Stream.exec(view(None, init))
    val loop = drawing match
      case Drawing.EveryMessage =>
        Loop(init, first ++ messages, onError) { (m, msg) =>
          IO(update(m, msg)).flatMap(next => view(Some(m), next).as(next))
        }
      case Drawing.PerBatch =>
        // `chunks`: what the stream has ready when the loop asks, so what
        // arrived while the last view ran comes as one batch.
        Loop.weighted(init, first ++ messages.chunks, (c: Chunk[Msg]) => c.size, onError) { (m, batch) =>
          IO(batch.foldLeft(m)(update)).flatMap(next => view(Some(m), next).as(next))
        }
    loop.map(new Mvu(_))
