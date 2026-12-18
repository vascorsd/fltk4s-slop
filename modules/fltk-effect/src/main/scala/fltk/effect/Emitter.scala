package fltk.effect

import cats.effect.{IO, Resource}
import cats.effect.std.Queue
import cats.effect.std.unsafe.UnboundedQueue
import fs2.Stream

/** A stream fed by plain callbacks, for the event sources fltk-effect has no
  * stream of its own for: menu items, tree / table / text-buffer callbacks,
  * handle and draw hooks, FLTK timeouts. The core callback calls `emit`
  * (take the snapshot you need right there, as with [[Widget.callbacks]]),
  * code running in `IO` calls `send`, and the program consumes `stream`.
  *
  * `emit` never blocks and can be called from any thread. Values are kept in
  * order and none is lost: the stream gets everything emitted after the
  * resource was acquired, even before it is pulled. It ends when the resource
  * is released; later emits are dropped. One consumer.
  */
final class Emitter[A] private (q: UnboundedQueue[IO, Option[A]]):
  @volatile private var open = true

  def emit(a: A): Unit = if open then q.unsafeOffer(Some(a))

  /** [[emit]] as an effect, for code that runs in `IO` (a fiber, a self-test). */
  def send(a: A): IO[Unit] = IO(emit(a))

  def stream: Stream[IO, A] = Stream.fromQueueNoneTerminated(q)

  private def close(): Unit =
    open = false
    q.unsafeOffer(None)

object Emitter:
  def apply[A]: Resource[IO, Emitter[A]] =
    Resource.make(Queue.unsafeUnbounded[IO, Option[A]].map(new Emitter(_)))(e => IO(e.close()))
