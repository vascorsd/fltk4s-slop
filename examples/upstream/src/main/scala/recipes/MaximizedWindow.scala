// Written for this repository's manual (docs/manual/recipes.md). CC0-1.0 (LICENSE). See NOTICE.md.

package recipes

import fltk.*

/** A window that starts maximized, with a button to restore or maximize it
  * again. FLTK's `maximize()` does nothing unless the window is shown,
  * top-level, resizable and not fullscreen (`Fl_Window::maximize` in
  * src/Fl_Window.cxx).
  */
object MaximizedWindow extends harness.Example:
  def source = harness.Source.recipe(
    "I want a window that opens maximized",
    harness.Ref("Fl_Window::maximize (FLTK 1.4)", "https://www.fltk.org/doc-1.4/classFl__Window.html"),
  )

  private var window: Window = null // test-only
  private var toggle: Button = null // test-only

  def run(): Unit =
    // ANCHOR: ui
    val window = Window(400, 300, "Maximized")
    val toggle = Button(130, 130, 140, 40, "Restore")
    window.end()
    window.resizable(toggle) // maximize() needs a resizable window; the button grows with it

    toggle.setCallback { _ =>
      if window.maximizeActive then
        window.unMaximize()
        toggle.label = "Maximize"
      else
        window.maximize()
        toggle.label = "Restore"
    }

    window.show()     // maximize() does nothing before show()
    window.maximize()
    this.window = window; this.toggle = toggle // test-only
    App.run()
    // ANCHOR_END: ui

  override def selfTest(): Unit =
    assert(window.maximizeActive, "not maximized after maximize()")
    toggle.doCallback()
    assert(!window.maximizeActive && toggle.label == "Maximize", "restore")
    toggle.doCallback()
    assert(window.maximizeActive && toggle.label == "Restore", "maximize again")
    // The documented preconditions: a window that isn't resizable ignores it.
    val fixed = Window(200, 100, "fixed")
    fixed.end(); fixed.show()
    fixed.maximize()
    assert(!fixed.maximizeActive, "a non-resizable window was maximized")
    fixed.delete()

  override def finalCheck(): Unit =
    // Cocoa resizes the window asynchronously; by now it fills the work area's width.
    val (_, _, waW, _) = Screen.workArea(window.screenNum)
    assert(window.w >= waW - 20, s"maximized width ${window.w} vs work area $waW")
