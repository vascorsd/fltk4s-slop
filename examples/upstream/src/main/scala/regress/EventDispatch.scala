package regress

import fltk.*

/** `App.setEventDispatch`, FLTK's `Fl::event_dispatch`: the function sees
  * every event with its window before the widgets do, delivers it with
  * `App.deliver` (`Fl::handle_`) or drops it, and an exception in it is
  * reported while the event is still delivered. `resetEventDispatch` gives
  * FLTK its own delivery back. The events are custom ones (numbers above
  * 30), sent with `App.handle` (`Fl::handle`, which calls the dispatcher):
  * they carry no event data, which cfltk can't set.
  */
object EventDispatch extends harness.Example:
  def source = harness.Source.regression(
    "App.setEventDispatch / deliver / resetEventDispatch",
    harness.Ref("Fl::handle and Fl::handle_", harness.Project.Fltk.url("src/Fl.cxx#L1359-L1366")),
  )

  private val Keep = Event(1000) // delivered by the dispatcher
  private val Drop = Event(1001) // dropped by the dispatcher

  private var win: Window = null
  private var received    = Vector.empty[Event] // what reached the window

  def run(): Unit =
    win = Window(320, 80, "event dispatch")
    win.end()
    win.handle { (_, e) =>
      if e == Keep || e == Drop then { received :+= e; true } else false
    }
    win.show()
    App.run()

  override def selfTest(): Unit =
    var seen = Vector.empty[(Event, Boolean)]
    App.setEventDispatch { (e, w) =>
      seen :+= (e, w.exists(_.raw == win.raw))
      if e == Drop then false else App.deliver(e, w)
    }
    try
      assert(App.handle(Keep, win), "a delivered event the window used should return true")
      assert(!App.handle(Drop, win), "a dropped event should return false")
      assert(received == Vector(Keep), s"the window got $received")
      assert(seen.filter(p => p._1 == Keep || p._1 == Drop) == Vector((Keep, true), (Drop, true)), s"the dispatcher saw $seen")

      // an exception in the dispatcher: reported, and the event still delivered
      val errorsBefore = App.errorCount
      val onError0     = App.onError
      App.onError = _ => ()
      App.setEventDispatch((_, _) => throw IllegalStateException("from the dispatcher"))
      try App.handle(Drop, win)
      finally App.onError = onError0
      assert(App.errorCount == errorsBefore + 1, s"errors ${App.errorCount - errorsBefore}")
      App.errorCount = errorsBefore
      assert(received == Vector(Keep, Drop), s"event lost after an exception: $received")
    finally App.resetEventDispatch()

    // FLTK's own delivery again: nothing is dropped, and the dispatcher sees nothing
    val before = seen.size
    App.handle(Drop, win)
    assert(received == Vector(Keep, Drop, Drop) && seen.size == before, s"got $received, ${seen.size - before} seen")
