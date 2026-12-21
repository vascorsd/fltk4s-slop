// Regression tests for the fltk-effect layer, written for this repo. No copyright
// is claimed; CC0-1.0 (LICENSE). See docs/FP-VS-CORE.md, "Changes to fltk-effect".

package regress

import cats.effect.{IO, Ref}
import fs2.Stream
import scala.concurrent.duration.*

import fltk.effect.{Emitter, Gui}
import harness.Check

/** `fltk.effect.Mvu` and `Loop`, moved from the examples' harness into the
  * library: messages in order, one view per message with the previous model,
  * `after` waiting for exactly its message, and a failing step or update
  * reaching `onError` once and failing `failed` and `after` instead of hanging.
  * `Drawing.PerBatch`: a burst of messages is updated in full but drawn a few
  * times, counted as its messages, and `after` still waits for its own.
  */
object EffectMvu extends EffectRegression:
  def name = "regress/effect_mvu"

  def selfTest(gui: Gui, ui: Basic): IO[Unit] =
    for
      views <- Ref[IO].of(Vector.empty[(Option[Int], Int)])
      model <- fltk.effect.Mvu(0, Stream(1, 2, 3))(_ + _)((prev, m) => views.update(_ :+ (prev, m))).use { mvu =>
                 views.get.iterateUntil(_.size == 4).timeout(3.seconds) >> mvu.model
               }
      seen  <- views.get
      _     <- Check(seen == Vector((None, 0), (Some(0), 1), (Some(1), 3), (Some(3), 6)) && model == 6, s"views $seen, model $model")
      // after: one message, waited for.
      got   <- Emitter[Int].use { em =>
                 fltk.effect.Mvu(10, em.stream)(_ * _)((_, _) => IO.sleep(20.millis)).use { mvu =>
                   for a <- mvu.after(em.send(2)); b <- mvu.after(em.send(3)) yield (a, b)
                 }
               }
      _     <- Check(got == (20, 60), s"after: $got")
      // A failing step: onError once, failed and after fail.
      errs  <- Ref[IO].of(0)
      out   <- Emitter[Int].use { em =>
                 fltk.effect.Loop(0, em.stream, _ => errs.update(_ + 1)) { (s, m) =>
                   if m == 2 then IO.raiseError(IllegalStateException("step 2")) else IO.pure(s + m)
                 }.use { loop =>
                   for
                     one  <- loop.after(em.send(1))
                     two  <- loop.after(em.send(2)).attempt.timeout(3.seconds)
                     fail <- loop.failed.attempt.timeout(3.seconds)
                   yield (one, two.left.map(_.getMessage), fail.left.map(_.getMessage))
                 }
               }
      n     <- errs.get
      _     <- Check(out == (1, Left("step 2"), Left("step 2")) && n == 1, s"failing step: $out, onError ran $n times")
      // A throwing update fails the loop the same way (it runs inside IO).
      thrown <- fltk.effect.Mvu(0, Stream(1))((_, _) => throw ArithmeticException("update"))((_, _) => IO.unit)
                  .use(_.failed.attempt.timeout(3.seconds))
      _     <- Check(thrown.left.toOption.exists(_.getMessage == "update"), s"throwing update: $thrown")
      // PerBatch: 10 000 messages sent at once, with a view that takes 5 ms.
      // Every one is updated; the views are a handful, not 10 000.
      burst <- Emitter[Int].use { em =>
                 Ref[IO].of(0).flatMap { drawn =>
                   val view = (_: Option[Int], _: Int) => drawn.update(_ + 1) >> IO.sleep(5.millis)
                   fltk.effect.Mvu(0, em.stream, drawing = fltk.effect.Drawing.PerBatch)(_ + _)(view).use { mvu =>
                     for
                       _       <- IO((1 to 10000).foreach(em.emit))
                       _       <- mvu.handled.iterateUntil(_ == 10000).timeout(10.seconds)
                       sum     <- mvu.model
                       views   <- drawn.get
                       // Quiet again: one message, one view, and after waits for it.
                       one     <- mvu.after(em.send(7))
                       views2  <- drawn.get
                     yield (sum, views, one, views2 - views)
                   }
                 }
               }
      _     <- Check(burst._1 == 50005000 && burst._3 == 50005007 && burst._4 == 1, s"PerBatch: $burst")
      _     <- Check(burst._2 > 1 && burst._2 < 100, s"PerBatch drew ${burst._2} times for 10 000 messages")
    yield ()
