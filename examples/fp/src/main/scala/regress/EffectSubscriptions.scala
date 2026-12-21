// Regression tests for the fltk-effect layer, written for this repo. No copyright
// is claimed; CC0-1.0 (LICENSE). See docs/FP-VS-CORE.md, "Changes to fltk-effect".

package regress

import cats.effect.{IO, Ref}
import cats.syntax.all.*
import fs2.Stream
import scala.concurrent.duration.*

import fltk.effect.*
import harness.Check

/** `Mvu.withSubscriptions`: a timer that ticks exactly while the model is
  * running. Stopping cancels it (its finaliser has run once the model says
  * stopped, and the stream emits nothing after); starting again starts a new
  * one; releasing the Mvu cancels it. A subscription that fails fails the
  * loop. A tick sent just before the cancel can still arrive after Stop, so
  * the update ignores ticks while stopped, as a real one should.
  */
object EffectSubscriptions extends EffectRegression:
  def name = "regress/effect_subscriptions"

  enum Msg:
    case Start, Stop, Tick

  final case class M(running: Boolean = false, ticks: Int = 0)

  def update(m: M, msg: Msg): M = msg match
    case Msg.Start => m.copy(running = true)
    case Msg.Stop  => m.copy(running = false)
    case Msg.Tick  => if m.running then m.copy(ticks = m.ticks + 1) else m // late: sent before the cancel

  def selfTest(gui: Gui, ui: Basic): IO[Unit] =
    (Ref[IO].of(0), Ref[IO].of(0)).tupled.flatMap { (stops, emitted) =>
      def subs(m: M): Map[String, Stream[IO, Msg]] =
        if m.running then
          Map("tick" -> Stream.fixedRate[IO](20.millis).evalTap(_ => emitted.update(_ + 1)).as(Msg.Tick)
            .onFinalize(stops.update(_ + 1)))
        else Map.empty
      def ticking(mvu: Mvu[M]) = Check.eventually(mvu.model.flatTap(m => Check(m.ticks >= 3, s"$m")), 3.seconds)
      def state(mvu: Mvu[M], running: Boolean) =
        Check.eventually(mvu.model.flatTap(m => Check(m.running == running, s"$m")), 3.seconds)
      val timer = Emitter[Msg].use { em =>
        Mvu.withSubscriptions(M(), em.stream)(update)((_, _) => IO.unit)(subs).use { mvu =>
          for
            _  <- IO.sleep(100.millis)
            m0 <- mvu.model
            _  <- em.send(Msg.Start) >> ticking(mvu)
            _  <- em.send(Msg.Stop) >> state(mvu, false)
            s1 <- stops.get
            e1 <- emitted.get
            _  <- IO.sleep(150.millis)
            e2 <- emitted.get
            _  <- Check(m0.ticks == 0 && s1 == 1 && e1 == e2, s"stopped: before start $m0, finalised $s1, emitted $e1 then $e2")
            t  <- mvu.model.map(_.ticks)
            _  <- em.send(Msg.Start) >> state(mvu, true)
            _  <- Check.eventually(mvu.model.flatTap(m => Check(m.ticks > t, s"$m")), 3.seconds)
          yield ()
        }
      }
      for
        _ <- timer
        s <- stops.get
        _ <- Check(s == 2, s"release didn't cancel the running subscription: finalised $s times")
        // A failing subscription fails the loop.
        f <- Mvu.withSubscriptions(M(), Stream.empty)(update)((_, _) => IO.unit)(_ =>
               Map("bad" -> Stream.raiseError[IO](IllegalStateException("subscription")))
             ).use(_.failed.attempt.timeout(3.seconds))
        _ <- Check(f.left.exists(_.getMessage == "subscription"), s"a failing subscription: $f")
      yield ()
    }
