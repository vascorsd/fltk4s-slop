package fltk.effect

import cats.effect.{IO, Resource}
import cats.effect.std.Queue
import cats.effect.std.unsafe.UnboundedQueue
import fs2.Stream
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
  private final class Sub[A](val q: UnboundedQueue[IO, Option[Either[Throwable, A]]], snapshot: E => A):
    def offer(e: E): Unit =
      val r = try Right(snapshot(e)) catch case NonFatal(t) => Left(t)
      q.unsafeOffer(Some(r))
    def end(): Unit = q.unsafeOffer(None)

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
  def subscribe[A](snapshot: E => A)(install: => Unit): Resource[IO, Stream[IO, A]] =
    Resource
      .make(
        Queue.unsafeUnbounded[IO, Option[Either[Throwable, A]]].flatMap { q =>
          gui.exec {
            val s = Sub(q, snapshot)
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
      .map(s => Stream.fromQueueNoneTerminated(s.q).rethrow)

  /** A hot stream: events from the moment it has subscribed. */
  def stream[A](snapshot: E => A)(install: => Unit): Stream[IO, A] =
    Stream.resource(subscribe(snapshot)(install)).flatten
