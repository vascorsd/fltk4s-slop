package fltkexamples

import fltk.*
import harness.Find

/** Checks [[FluidCallback]] from outside. A second window of the same class
  * is made and its Exit pressed: the static callback finds that window's
  * object, whose virtual callback deletes it, and only it. The first stays
  * (for the screenshot). What the callbacks print is checked too.
  */
object FluidCallbackCheck extends harness.Example:
  def source = harness.Source.fltk("examples/fluid-callback.fl")
  def run(): Unit = Find.keepingOutput(_root_.fltkexamples.FluidCallback.main(Array.empty))

  override def selfTest(): Unit =
    val first = Find.window
    assert(first.label == "Virtual Callback Test" && (first.w, first.h) == (300, 100), s"the window: ${first.label}")
    val second = _root_.fltkexamples.FluidCallback.AppWindow(300, 100, "Second")
    assert(App.windows.size == 2, s"${App.windows.size} windows")
    val exit = second.window.children.collectFirst { case b: Button => b }.get
    assert(exit.label == "Exit: invokes virtual callback", exit.label)
    Find.press(exit)
    assert(second.window.isDeleted && !first.isDeleted, "the wrong window was deleted")
    assert(Find.window.label == "Virtual Callback Test", "the first window isn't the one left")
    val printed = Find.printed
    assert(printed == List("Creating new App", "Creating new App",
      "Executing  static callback Cb_Bn_static,  value = 77",
      "Executing virtual callback Cb_Bn_virtual, value = 77", "Closing and deleting App"), s"printed: $printed")
