package fltk.effect

import cats.effect.{IO, Resource}
import cats.effect.std.{Queue, Supervisor}
import cats.syntax.all.*
import fs2.Stream
import scala.collection.mutable
import scala.concurrent.Promise
import scala.util.control.NonFatal

import fltk.App

/** What an update of a [[SyncMvu]] asks for besides the next model: effects,
  * run as fibers once the view is done. An effect's result, if it has one,
  * is the next message.
  */
final class Cmd[+Msg] private (private[effect] val effects: Vector[IO[Option[Msg]]]):
  def ++[B >: Msg](more: Cmd[B]): Cmd[B] = new Cmd(effects ++ more.effects)
  def isEmpty: Boolean = effects.isEmpty

object Cmd:
  /** Nothing to do. */
  val none: Cmd[Nothing] = new Cmd(Vector.empty)

  /** Runs `io`; its result is the next message. */
  def perform[Msg](io: IO[Msg]): Cmd[Msg] = new Cmd(Vector(io.map(Some(_))))

  /** Runs `io`, which sends no message (a write to a file, a log line). */
  def run(io: IO[Unit]): Cmd[Nothing] = new Cmd(Vector(io.as(None)))

  /** All of `cmds`, started in order, run concurrently. */
  def batch[Msg](cmds: Cmd[Msg]*): Cmd[Msg] = new Cmd(cmds.toVector.flatMap(_.effects))

/** Model / update / view on the GUI thread, made by [[Mvu.sync]].
  *
  * [[dispatch]] runs `update` and the view right away, inside the callback
  * that called it, so when the callback returns the window already shows
  * the new model: no hop to a fiber and back, and nothing the user does in
  * between can see the old state. Effects are [[Cmd]]s: they run as fibers
  * after the view, and their messages come back through the GUI thread.
  *
  * A message dispatched while another is being handled (by the view: setting
  * a widget can call a callback) waits until that one is done, then is
  * handled: updates and views never nest. Messages are handled in order.
  *
  * If `update`, the view or an effect throws, the loop stops: later messages
  * are ignored, `onError` runs once, and [[failed]] fails.
  */
final class SyncMvu[M, Msg] private[effect] (
    gui: Gui,
    init: M,
    update: (M, Msg) => (M, Cmd[Msg]),
    view: (Option[M], M) => Unit,
    effects: cats.effect.std.unsafe.UnboundedQueue[IO, IO[Unit]],
    onError: Throwable => IO[Unit],
):
  // GUI thread only.
  private var current: M    = init
  private var count: Long   = 0
  private var handling      = false
  private var stopped       = false
  private val pending       = mutable.Queue.empty[Msg]
  private val failure       = Promise[Nothing]()

  /** Handles `msg` now: update, then view, then the messages that arrived
    * meanwhile. GUI thread, typically in a callback:
    * `button.setCallback(_ => mvu.dispatch(Msg.Save))`. Ignored once the
    * loop has failed or been released.
    */
  def dispatch(msg: Msg): Unit =
    App.checkThread()
    if !stopped then
      pending.enqueue(msg)
      if !handling then
        handling = true
        try
          while pending.nonEmpty && !stopped do
            val m = pending.dequeue()
            try
              val (next, cmd) = update(current, m)
              val prev        = current
              current = next
              count += 1
              view(Some(prev), next)
              cmd.effects.foreach(e => effects.unsafeOffer(e.flatMap(_.traverse_(send))))
            catch case NonFatal(e) => fail(e)
        finally handling = false

  /** [[dispatch]] from any fiber: returns once the message has been handled
    * and drawn.
    */
  def send(msg: Msg): IO[Unit] = gui.exec(dispatch(msg))

  /** The model now. */
  def model: IO[M] = gui.exec(current)

  /** How many messages have been handled. */
  def handled: IO[Long] = gui.exec(count)

  /** Fails with the loop's error if it fails; never completes otherwise. */
  def failed: IO[Nothing] = IO.fromFuture(IO(failure.future))

  /** GUI thread. */
  private[effect] def fail(e: Throwable): Unit =
    if !stopped then
      stopped = true
      pending.clear()
      effects.unsafeOffer(onError(e).attempt.void)
      failure.tryFailure(e)

  /** GUI thread. */
  private[effect] def start(): Unit =
    try view(None, init)
    catch case NonFatal(e) => fail(e)

  /** GUI thread. */
  private[effect] def stop(): Unit =
    stopped = true
    pending.clear()

private[effect] object SyncMvu:
  def apply[M, Msg](gui: Gui, init: M, onError: Throwable => IO[Unit])(update: (M, Msg) => (M, Cmd[Msg]))(
      view: (Option[M], M) => Unit
  ): Resource[IO, SyncMvu[M, Msg]] =
    for
      fibers  <- Supervisor[IO](await = false)
      effects <- Resource.eval(Queue.unsafeUnbounded[IO, IO[Unit]])
      mvu      = new SyncMvu(gui, init, update, view, effects, onError)
      // Effects run as fibers; one that fails stops the loop.
      _       <- Stream.fromQueueUnterminated(effects)
                   .foreach(e => fibers.supervise(e.handleErrorWith(err => gui.exec(mvu.fail(err)).attempt.void)).void)
                   .compile.drain.background
      _       <- Resource.make(gui.exec(mvu.start()))(_ => gui.exec(mvu.stop()).attempt.void)
    yield mvu
