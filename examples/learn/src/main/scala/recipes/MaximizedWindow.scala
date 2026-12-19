// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** A window that opens maximized, with a button to restore or maximize it again.
  * FLTK's maximize() does nothing unless the window is shown, top-level,
  * resizable and not fullscreen.
  */
object MaximizedWindow:
  def main(args: Array[String]): Unit =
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

    window.show() // maximize() does nothing before show()
    window.maximize()
    App.run()
