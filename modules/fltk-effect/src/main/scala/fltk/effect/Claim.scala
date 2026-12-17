package fltk.effect

import cats.effect.{IO, Resource}
import fs2.Stream

import fltk.{App, EventInfo}

// Low-level events a program TAKES, as a stream. `Widget.events` only
// observes (its hook returns false, so the widget's own handling decides),
// but FLTK sends some events (Drag, Release, keys) only to a widget that
// returned true for the event before it (Push, Focus): code that paints with
// the mouse, or reacts to keys in a window, has to say "mine".

extension [W <: fltk.Widget](w: Widget[W])
  /** Every low-level event for which `claim` is true, taken by the widget
    * (its `handle` returns true, as a core `handle` hook returning true
    * would) and emitted with FLTK's event state at that moment. Other events
    * are left to the widget's own handling.
    *
    * `claim` runs on the GUI thread in the hook, so it must be a quick, pure
    * test of the event (its type, key, button...): the reaction belongs in
    * the stream. FLTK's own handling runs first (the core default), as in a
    * core `handle` hook.
    *
    * Owns the widget's `handle` hook while the resource is in use, so it
    * can't be combined with [[Widget.events]] on the same widget (or a
    * second `subscribeClaimedEvents`); the hook is removed on release.
    * The stream ends when the widget is deleted.
    */
  def subscribeClaimedEvents(claim: EventInfo => Boolean): Resource[IO, Stream[IO, EventInfo]] =
    val hub = Hub[EventInfo](w.gui)
    val hook = Resource.make(w.gui.exec {
      val c = w.core
      c.onDelete(() => hub.close())
      c.handle { (_, e) =>
        // The event number comes from the hook (see `Widget.events`).
        val info = App.eventInfo().copy(event = e)
        if claim(info) then { hub.publish(info); true } else false
      }
    })(_ => w.gui.exec(if !w.core.isDeleted then w.core.clearHandle()).handleError(_ => ()))
    hook.flatMap(_ => hub.subscribe(identity)(()))
