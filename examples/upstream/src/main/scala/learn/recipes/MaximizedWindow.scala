package learn.recipes

import fltk.*
import harness.Find

/** A window that starts maximized, with a button to restore or maximize it
  * again. FLTK's `maximize()` does nothing unless the window is shown,
  * top-level, resizable and not fullscreen (`Fl_Window::maximize` in
  * src/Fl_Window.cxx).
  */
object MaximizedWindow extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/MaximizedWindow.scala",
    "I want a window that opens maximized",
    harness.Ref("Fl_Window::maximize (FLTK 1.4)", "https://www.fltk.org/doc-1.4/classFl__Window.html"),
  )
  def run(): Unit = _root_.recipes.MaximizedWindow.main(Array.empty)

  private var window: WindowExt = null

  override def selfTest(): Unit =
    window = Find.window
    val toggle = Find.labelled[Button]("Restore")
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
