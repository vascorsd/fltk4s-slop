// Ported from FLTK `examples/fluid-callback.fl` (a FLUID file, translated by hand)
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/fluid-callback.fl
//   The file has no copyright line; FLTK is Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkexamples

import scala.collection.mutable

import fltk.*

/** FLTK examples/fluid-callback.fl: a window class whose button has a static
  * callback with user data (77). The static callback finds the window's
  * object and calls its "virtual" callback, which deletes the window.
  *
  * The .fl's main is `App(300, 100, "Virtual Callback Test");`, which in C++
  * makes a temporary, destroyed at the end of the statement; the port keeps
  * the window, as the file's comment describes the program.
  */
object FluidCallback:
  /** FLUID's `class App : Fl_Window` (`App` is fltk-core's event loop here). */
  final class AppWindow(w: Int, h: Int, label: String):
    // Constructor
    println("Creating new App")
    val window = Window(w, h, label)
    private val exitCb = Button(20, 20, 260, 60, "Exit: invokes virtual callback")
    exitCb.setCallback(AppWindow.cbBnStatic(_, 77))
    window.end()
    AppWindow.byWindow(window) = this
    window.show()

    /** The virtual destructor. */
    def close(): Unit =
      println("Closing and deleting App")
      AppWindow.byWindow.remove(window)
      window.delete() // deleting a window hides it

    /** The virtual callback method. */
    def cbBnVirtual(v: Int): Unit =
      println(s"Executing virtual callback Cb_Bn_virtual, value = $v")
      close()

  object AppWindow:
    /** What C++ gets by casting `w->window()` to `App*`. */
    private[FluidCallback] val byWindow = mutable.Map.empty[WindowExt, AppWindow]

    /** The static callback method. */
    def cbBnStatic(w: Widget, v: Int): Unit =
      println(s"Executing  static callback Cb_Bn_static,  value = $v")
      w.window.flatMap(byWindow.get).foreach(_.cbBnVirtual(v))

  def main(args: Array[String]): Unit =
    AppWindow(300, 100, "Virtual Callback Test")
    App.run()
