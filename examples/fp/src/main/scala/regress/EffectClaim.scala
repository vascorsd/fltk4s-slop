// Regression tests for the fltk-effect layer, written for this repo. No copyright
// is claimed; CC0-1.0 (LICENSE). See docs/FP-VS-CORE.md, "Changes to fltk-effect".

package regress

import cats.effect.IO
import cats.syntax.all.*
import scala.concurrent.duration.*

import fltk.effect.*
import harness.Check

/** `subscribeClaimedEvents` takes the events its predicate accepts (the
  * widget's `handle` returns true, so FLTK keeps sending the drag / release /
  * keys that follow) and emits them, in order, with the event the hook got;
  * it leaves the others to the widget. Releasing it removes the hook.
  */
object EffectClaimedEvents extends EffectRegression:
  def name = "regress/effect_claimed_events"

  def selfTest(gui: Gui, ui: Basic): IO[Unit] =
    val frame = ui.group // a plain group takes no Push by itself
    val send  = frame.exec(g => List(Event.Push, Event.Paste, Event.Drag, Event.Released).map(g.handleEvent))
    for
      taken <- frame.subscribeClaimedEvents(e => e.event == Event.Push || e.event == Event.Drag).use { events =>
                 for
                   r  <- send
                   es <- events.take(2).compile.toList.timeout(3.seconds)
                   _  <- Check(es.map(_.event) == List(Event.Push, Event.Drag), s"emitted ${es.map(_.event)}")
                 yield r
               }
      _     <- Check(taken == List(true, false, true, false), s"taken: $taken")
      after <- send
      _     <- Check(after == List(false, false, false, false), s"still taken after release: $after")
    yield ()

/** A widget's `handle` hook has one owner. `events` and claimed events used
  * to replace each other's hook silently (and a claimed-events hook inherited
  * the "our hook first" order `events` leaves behind). Now the second one
  * fails with IllegalStateException; a claimed-events subscription can be
  * taken again after release, and its stream ends on release. `events`
  * gives the hook back when its last subscription is released (it used to
  * keep it for good).
  */
object EffectHandleHookOwner extends EffectRegression:
  def name = "regress/effect_handle_hook_owner"

  private def refused[A](r: cats.effect.Resource[IO, A]): IO[Boolean] =
    r.use(_ => IO.pure(false)).recover { case _: IllegalStateException => true }

  def selfTest(gui: Gui, ui: Basic): IO[Unit] =
    val claimPush = (e: fltk.EventInfo) => e.event == Event.Push
    for
      // claimed, then a second claim or events while it is held: refused
      both <- ui.group.subscribeClaimedEvents(claimPush).use { _ =>
                (refused(ui.group.subscribeClaimedEvents(claimPush)), refused(ui.group.subscribeEvents)).tupled
              }
      _    <- Check(both == (true, true), s"second owner accepted while claimed: $both")
      // released: it can be claimed again, and its stream ends on release
      ended <- ui.group.subscribeClaimedEvents(claimPush).use(s => IO.pure(s)).flatMap(_.compile.drain.timeout(3.seconds).as(true))
      _    <- Check(ended, "claimed stream didn't end on release")
      // while the button's events are subscribed (twice), claiming it is refused
      busy <- (ui.button.subscribeEvents, ui.button.subscribeEvents).tupled.use { _ =>
                refused(ui.button.subscribeClaimedEvents(claimPush))
              }
      _    <- Check(busy, "claimed events accepted on a widget whose events have subscribers")
      // once the last events subscription is released, the hook is free again
      free <- ui.button.subscribeClaimedEvents(claimPush).use(_ => IO.pure(true)).recover { case _: IllegalStateException => false }
      _    <- Check(free, "claiming refused after the last events subscription was released")
      // and events can be subscribed again after the claim is released, and see events
      seen <- ui.button.subscribeEvents.use { s =>
                ui.button.exec(_.handleEvent(Event.Enter)) >> s.take(1).compile.toList.timeout(3.seconds)
              }
      _    <- Check(seen.map(_.event) == List(Event.Enter), s"events after a claim: ${seen.map(_.event)}")
    yield ()
