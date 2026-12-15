package fltk.effect

import cats.effect.{IO, Resource}
import cats.effect.std.Queue
import cats.effect.std.unsafe.UnboundedQueue
import fs2.Stream
import scala.collection.mutable

/** Turns a GUI-thread callback into any number of fs2 Streams.
  *
  * The callback side is impure and synchronous: FLTK calls us on the GUI
  * thread and we must return immediately. `UnboundedQueue.unsafeOffer` is
  * exactly that: a non-blocking push into a cats-effect queue, no Dispatcher.
  *
  * Each subscriber gets its own queue, so one slow consumer doesn't slow the
  * others (or the UI). Events are delivered in order. When the widget is
  * deleted the hub is closed and every stream ends.
  *
  * `subs`/`closed` are only touched on the GUI thread (callbacks run there,
  * subscribe/unsubscribe hop there with `gui.exec`), so no locking needed.
  */
private[effect] final class Hub[A](gui: Gui):
  private val subs   = mutable.ArrayBuffer.empty[UnboundedQueue[IO, Option[A]]]
  private var closed = false

  def hasSubscribers: Boolean = subs.nonEmpty

  /** GUI thread. */
  def emit(a: A): Unit = subs.foreach(_.unsafeOffer(Some(a)))

  /** GUI thread. Ends all streams. */
  def close(): Unit =
    if !closed then
      closed = true
      subs.foreach(_.unsafeOffer(None))
      subs.clear()

  /** A hot stream: events from the moment it starts running. */
  def stream: Stream[IO, A] =
    val subscription = Resource.make(
      Queue.unsafeUnbounded[IO, Option[A]].flatTap { q =>
        gui.exec(if closed then q.unsafeOffer(None) else subs += q)
      }
    )(q => gui.exec(subs -= q).void)
    Stream.resource(subscription).flatMap(Stream.fromQueueNoneTerminated(_))
