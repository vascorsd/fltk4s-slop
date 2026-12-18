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
    * Owns the widget's `handle` hook while the resource is in use: acquiring
    * it fails with IllegalStateException if [[Widget.events]] was ever
    * subscribed on the widget or another claimed-events subscription is in
    * use. The hook is removed on release. The stream ends on release or when
    * the widget is deleted.
    */
  def subscribeClaimedEvents(claim: EventInfo => Boolean): Resource[IO, Stream[IO, EventInfo]] =
    subscribeHandledEvents((_, e) => Option.when(claim(e))(e))(_ => true)

  /** The general form of [[subscribeClaimedEvents]]: `snapshot` runs on the
    * GUI thread in the hook for every event, with the widget and FLTK's event
    * state, and may read other GUI state at that moment (as a callback
    * snapshot does). The events it gives `Some` for are emitted; `claim` then
    * says whether the widget takes the event (its `handle` returns true) or
    * leaves it to its own handling. Both must be quick and side-effect free.
    * Same ownership rules as [[subscribeClaimedEvents]].
    */
  def subscribeHandledEvents[A](snapshot: (W, EventInfo) => Option[A])(claim: A => Boolean): Resource[IO, Stream[IO, A]] =
    val hub = Hub[A](w.gui)
    val hook = Resource.make(w.gui.exec {
      val c = w.core
      if w.claimed || w.handleSet then
        throw IllegalStateException(s"$w: its handle hook is already used (by events or another claimed-events subscription)")
      w.claimed = true
      c.onDelete(() => hub.close())
      c.superHandleFirst(true) // FLTK's own handling first, then ours: the result is their OR
      c.handle { (x, e) =>
        // The event number comes from the hook (see `Widget.events`).
        snapshot(x, App.eventInfo().copy(event = e)) match
          case Some(a) => hub.publish(a); claim(a)
          case None    => false
      }
    })(_ =>
      w.gui.exec {
        hub.close()
        w.claimed = false
        if !w.core.isDeleted then w.core.clearHandle()
      }.handleError(_ => ()))
    hook.flatMap(_ => hub.subscribe(identity)(()))
