package regress

import fltk.*

/** Pitfall: an exception thrown in a draw hook unwinds into C++ (FLTK's draw
  * loop) unless caught at the trampoline. It must be reported through
  * `App.onError`, counted, and drawing must go on.
  */
object DrawHookThrows extends harness.Example:
  def source = harness.Source.regression(
    "a draw hook that throws is reported, no crash",
    harness.Ref("fltk-rs draw shim wraps the closure in catch_unwind", harness.Project.FltkRs.url("fltk/src/macros/widget.rs#L923-L932")),
    harness.Ref("MoonFLTK subclass.cc: lua_error longjmps through FLTK draw", harness.Project.MoonFltk.url("src/subclass.cc#L44-L58")),
    harness.Ref("go-fltk text_test.go: a panic unwinding through Run()", harness.Project.GoFltk.url("text_test.go#L8-L35")),
    harness.Ref("fltkhs #148: uncaught exception in a callback killed apps", "https://github.com/deech/fltkhs/issues/148"),
    harness.Ref("our trampolines' guard", "modules/fltk-core/src/main/scala/fltk/Callbacks.scala"),
  )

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
    // Keep the expected error; anything else goes to the usual handler and,
    // still counted in App.errorCount, fails the run.
    App.onError = t => if t.getMessage == "boom from draw" then seen ::= t else savedHandler(t)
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
      // the expected exceptions don't fail the smoke run; unexpected ones do
      App.errorCount -= seen.length
      App.onError = savedHandler
