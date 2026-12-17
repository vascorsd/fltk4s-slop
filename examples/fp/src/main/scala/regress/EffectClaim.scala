// Regression tests for the fltk-effect layer, written for this repo. No copyright
// is claimed; CC0-1.0 (LICENSE). See docs/FP-VS-CORE.md, "Changes to fltk-effect".

package regress

import cats.effect.IO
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
