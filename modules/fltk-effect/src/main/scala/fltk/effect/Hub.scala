package fltk.effect

import cats.effect.{IO, Resource}
import cats.effect.std.Queue
import cats.effect.std.unsafe.UnboundedQueue
import fs2.{Chunk, Stream}
import scala.collection.mutable
import scala.util.control.NonFatal

/** Turns a GUI-thread callback into any number of fs2 Streams.
  *
  * The callback side is impure and synchronous: FLTK calls us on the GUI
  * thread and we must return immediately. Each subscriber's `snapshot`
  * function runs right there, when the callback starts (event data and
  * widget state are only valid then: a nested event loop, e.g. a dialog,
  * changes them), and the result goes into that subscriber's queue with
  * `UnboundedQueue.unsafeOffer`: a non-blocking push, no Dispatcher.
  *
  * Each subscriber gets its own queue, so one slow consumer doesn't slow the
  * others (or the UI). Events are delivered in order. A snapshot that throws
  * fails that subscriber's stream only. When the widget is deleted the hub is
  * closed and every stream ends; a subscription's stream also ends when its
  * resource is released.
  *
  * Everything here is only touched on the GUI thread (callbacks run there,
  * subscribe/unsubscribe hop there with `gui.exec`), so no locking needed.
  */
private[effect] final class Hub[E](gui: Gui):
  private final class Sub[A](val sink: Sink[A], snapshot: E => A):
    def offer(e: E): Unit =
      val r = try Right(snapshot(e)) catch case NonFatal(t) => Left(t)
      sink.offer(r)
    def end(): Unit = sink.end()

  private val subs   = mutable.ArrayBuffer.empty[Sub[?]]
  private var closed = false
  private var onEmpty: () => Unit = () => ()

  def hasSubscribers: Boolean = subs.nonEmpty

  /** GUI thread. Runs `f` (on the GUI thread) whenever a released
    * subscription leaves no subscriber, so a lazily installed hook can be
    * removed. Not when the hub is closed.
    */
  def whenEmpty(f: => Unit): Unit = onEmpty = () => f

  /** GUI thread. */
  def publish(e: E): Unit = subs.toArray.foreach(_.offer(e)) // a copy: snapshots may run GUI code

  /** GUI thread. Ends all streams. */
  def close(): Unit =
    if !closed then
      closed = true
      subs.foreach(_.end())
      subs.clear()

  /** A stream that already receives events once the resource is acquired:
    * nothing is lost between subscribing and pulling. `install` runs on the
    * GUI thread before the subscription (to hook the callback lazily).
    */
  def subscribe[A](snapshot: E => A, buffering: Buffering = Buffering.Unbounded)(
      install: => Unit
  ): Resource[IO, Stream[IO, A]] =
    Resource
      .make(
        Sink[A](buffering).flatMap { sink =>
          gui.exec {
            val s = Sub(sink, snapshot)
            if closed then s.end()
            else
              install
              subs += s
            s
          }
        }
      )(s =>
        // Unsubscribe, and end the stream: a consumer still pulling from it
        // after release would otherwise wait forever. A dead GUI has no
        // subscribers left; end the stream anyway.
        gui.exec {
          subs -= s
          s.end()
          if subs.isEmpty && !closed then onEmpty()
        }.void.handleError(_ => s.end()))
      .map(_.sink.stream)

  /** A hot stream: events from the moment it has subscribed. */
  def stream[A](snapshot: E => A)(install: => Unit): Stream[IO, A] =
    Stream.resource(subscribe(snapshot)(install)).flatten

/** How a subscription keeps what its consumer hasn't taken yet. */
enum Buffering:
  /** Everything, in order (the default): nothing is lost, and memory grows
    * while the consumer is behind.
    */
  case Unbounded

  /** Only the newest: a consumer that falls behind gets the latest, for
    * events where only the current state matters (mouse moves, drags,
    * resizes, a slider's value).
    */
  case Latest

  /** At most `n`, the newest, in order: when full, the oldest is dropped. */
  case DropOldest(n: Int)

/** Where a subscriber's values wait. `offer` and `end` are called on the
  * GUI thread and never block; `stream` is pulled by the consumer.
  */
private[effect] sealed trait Sink[A]:
  def offer(r: Either[Throwable, A]): Unit
  def end(): Unit
  def stream: Stream[IO, A]

private[effect] object Sink:
  def apply[A](buffering: Buffering): IO[Sink[A]] = buffering match
    case Buffering.Unbounded     => Queue.unsafeUnbounded[IO, Option[Either[Throwable, A]]].map(Unbounded(_))
    case Buffering.Latest        => Queue.unsafeUnbounded[IO, Unit].map(Bounded(1, _))
    case Buffering.DropOldest(n) =>
      require(n > 0, s"DropOldest($n): keeps at least 1")
      Queue.unsafeUnbounded[IO, Unit].map(Bounded(n, _))

  private final class Unbounded[A](q: UnboundedQueue[IO, Option[Either[Throwable, A]]]) extends Sink[A]:
    def offer(r: Either[Throwable, A]): Unit = q.unsafeOffer(Some(r))
    def end(): Unit                          = q.unsafeOffer(None)
    def stream: Stream[IO, A]                = Stream.fromQueueNoneTerminated(q).rethrow

  /** The newest `capacity` values, in a ring guarded by `this`, and a
    * wake-up queue holding at most one pending signal, so neither grows
    * while the consumer stalls. An error is kept apart (never dropped): the
    * stream fails with it after the values before it. After `end`, what's
    * left is emitted, then the stream ends.
    */
  private final class Bounded[A](capacity: Int, wake: UnboundedQueue[IO, Unit]) extends Sink[A]:
    private val ring                       = mutable.ArrayDeque.empty[A]
    private var error: Option[Throwable]   = None
    private var ended                      = false
    private var signalled                  = false

    private def signal(): Unit = // inside synchronized
      if !signalled then
        signalled = true
        wake.unsafeOffer(())

    def offer(r: Either[Throwable, A]): Unit = synchronized {
      if !ended && error.isEmpty then
        r match
          case Right(a) =>
            ring += a
            if ring.size > capacity then ring.removeHead()
          case Left(t) => error = Some(t)
        signal()
    }

    def end(): Unit = synchronized {
      if !ended then
        ended = true
        signal()
    }

    /** Takes what's there: the values, and whether the stream is over. */
    private def drain(): (Vector[A], Option[Throwable], Boolean) = synchronized {
      signalled = false
      val values = ring.toVector
      ring.clear()
      (values, error, ended)
    }

    def stream: Stream[IO, A] =
      Stream.eval(wake.take >> IO(drain())).flatMap { (values, error, ended) =>
        val now = Stream.chunk(Chunk.from(values))
        error match
          case Some(t)       => now ++ Stream.raiseError[IO](t)
          case None if ended => now
          case None          => now ++ stream
      }
