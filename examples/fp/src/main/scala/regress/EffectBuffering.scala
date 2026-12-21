// Regression tests for the fltk-effect layer, written for this repo. No copyright
// is claimed; CC0-1.0 (LICENSE). See docs/FP-VS-CORE.md, "Changes to fltk-effect".

package regress

import cats.effect.IO
import cats.syntax.all.*
import scala.concurrent.TimeoutException
import scala.concurrent.duration.*

import fltk.effect.*
import harness.Check

/** Bounded subscriptions (`Buffering`): 100 000 mouse moves sent to a widget
  * whose consumers don't pull. `Latest` keeps the last one, `DropOldest(10)`
  * the last ten in order, `Unbounded` all of them; a subscription to the
  * same widget's callback still gets every click. A snapshot that throws
  * fails a bounded stream after the values before it.
  */
object EffectBuffering extends EffectRegression:
  def name = "regress/effect_buffering"

  val moves = 100000

  def selfTest(gui: Gui, ui: Basic): IO[Unit] =
    var n = 0 // GUI thread: which move is being sent
    val send = ui.button.exec { b =>
      for i <- 1 to moves do
        n = i
        b.handleEvent(Event.Move)
    }
    def movesOf(buffering: Buffering) =
      ui.button.subscribeEventsWith(e => (e.event, n), buffering).map(_.collect { case (Event.Move, i) => i })
    val subs = (movesOf(Buffering.Latest), movesOf(Buffering.DropOldest(10)), movesOf(Buffering.Unbounded),
      ui.button.subscribeCallbacks(_ => (), Buffering.Latest), ui.button.subscribeCallbacks(_ => ())).tupled
    val bounded = subs.use { (latest, last10, all, latestClick, clicks) =>
      for
        _     <- send // nobody pulls meanwhile
        _     <- ui.button.exec { b => b.doCallback(); b.doCallback(); b.doCallback() }
        l     <- latest.take(1).compile.toList.timeout(3.seconds)
        more  <- latest.take(1).compile.toList.timeout(300.millis).attempt
        t     <- last10.take(10).compile.toList.timeout(3.seconds)
        a     <- all.take(moves).compile.count.timeout(20.seconds)
        lc    <- latestClick.take(1).compile.count.timeout(3.seconds)
        c     <- clicks.take(3).compile.count.timeout(3.seconds)
        _     <- Check(l == List(moves), s"Latest gave $l")
        _     <- Check(more.left.exists(_.isInstanceOf[TimeoutException]), s"Latest had more: $more")
        _     <- Check(t == (moves - 9 to moves).toList, s"DropOldest(10) gave $t")
        _     <- Check(a == moves && lc == 1 && c == 3, s"Unbounded gave $a moves; clicks: latest $lc, all $c")
      yield ()
    }
    for
      _   <- bounded
      // A snapshot that throws at the 5th move: 1 to 4, then the error.
      got <- ui.button
               .subscribeEventsWith(e => if n == 5 then throw IllegalStateException("move 5") else n, Buffering.DropOldest(100))
               .use { s =>
                 ui.button.exec { b => for i <- 1 to 8 do { n = i; b.handleEvent(Event.Move) } } >>
                   s.attempt.take(5).compile.toList.timeout(3.seconds)
               }
      _   <- Check(got.collect { case Right(i) => i } == List(1, 2, 3, 4) && got.lastOption.exists(_.isLeft),
               s"a throwing snapshot: $got")
    yield ()
