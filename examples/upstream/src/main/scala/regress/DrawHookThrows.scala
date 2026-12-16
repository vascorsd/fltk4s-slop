package regress

import fltk.*

/** Pitfall: an exception thrown in a draw hook unwinds into C++ (FLTK's draw
  * loop) unless caught at the trampoline. It must be reported through
  * `App.onError`, counted, and drawing must go on.
  */
object DrawHookThrows extends harness.Example:
  def source = "regression test: a draw hook that throws is reported, no crash"

  private var bad: Frame  = null
  private var good: Frame = null
  private var goodDraws   = 0
  private var throwing    = false

  def run(): Unit =
    val win = Window().withSize(300, 200).withLabel("throwing draw hook")
    bad = Frame(0, 0, 150, 200, "bad")
    good = Frame(150, 0, 150, 200, "good")
    win.end()
    bad.draw { _ => if throwing then throw IllegalStateException("boom from draw") }
    good.draw { _ => goodDraws += 1 }
    win.show()
    App.run()

  override def selfTest(): Unit =
    val (savedCount, savedHandler) = (App.errorCount, App.onError)
    var seen: List[Throwable] = Nil
    App.onError = t => seen ::= t
    try
      val goodBefore = goodDraws
      throwing = true
      bad.redraw(); good.redraw()
      App.flush()
      assert(seen.exists(_.getMessage == "boom from draw"), s"not reported: $seen")
      assert(App.errorCount > savedCount, "not counted")
      assert(goodDraws > goodBefore, "drawing stopped after the exception")
      // the hook keeps working once it stops throwing
      throwing = false
      val n = seen.length
      bad.redraw(); App.flush()
      assert(seen.length == n, s"reported again: ${seen.take(seen.length - n)}")
    finally
      // the exception was expected: don't fail the smoke run for it
      App.errorCount = savedCount
      App.onError = savedHandler
