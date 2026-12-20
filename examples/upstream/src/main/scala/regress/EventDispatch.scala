package regress

import fltk.*
import harness.Find

/** `App.setEventDispatch`, FLTK's `Fl::event_dispatch`: the function sees
  * every event with its window before the widgets do, delivers it with
  * `App.deliver` (`Fl::handle_`) or drops it, and an exception in it is
  * reported while the event is still delivered. `resetEventDispatch` gives
  * FLTK its own delivery back.
  */
object EventDispatch extends harness.Example:
  def source = harness.Source.regression(
    "App.setEventDispatch / deliver / resetEventDispatch",
    harness.Ref("Fl::handle and Fl::handle_", harness.Project.Fltk.url("src/Fl.cxx#L1359-L1366")),
  )

  private var input: Input = null

  def run(): Unit =
    val win = Window(320, 80, "event dispatch")
    input = Input(80, 20, 200, 30, "Input:")
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    val win = Find.window
    input.takeFocus()
    var seen = Vector.empty[(Event, Boolean)]
    // a dispatcher that drops the key 'x' and delivers everything else
    App.setEventDispatch { (e, w) =>
      seen :+= (e, w.exists(_.raw == win.raw))
      if e == Event.KeyDown && App.eventText == "x" then false
      else App.deliver(e, w)
    }
    try
      Find.typeText("axb")
      assert(input.value == "ab", s"'x' should have been dropped: '${input.value}'")
      val keys = seen.filter(_._1 == Event.KeyDown)
      assert(keys.size == 3 && keys.forall(_._2), s"key events seen: $keys")

      // an exception in the dispatcher: reported, and the event still delivered
      val errorsBefore = App.errorCount
      val onError0     = App.onError
      App.onError = _ => ()
      App.setEventDispatch((_, _) => throw IllegalStateException("from the dispatcher"))
      try Find.typeText("c")
      finally App.onError = onError0
      assert(App.errorCount == errorsBefore + 1, s"errors ${App.errorCount - errorsBefore}")
      App.errorCount = errorsBefore
      assert(input.value == "abc", s"event lost after an exception: '${input.value}'")
    finally App.resetEventDispatch()

    // FLTK's own delivery again: 'x' goes through, and the dispatcher sees nothing
    val before = seen.size
    Find.typeText("x")
    assert(input.value == "abcx" && seen.size == before, s"'${input.value}', ${seen.size - before} events seen")
