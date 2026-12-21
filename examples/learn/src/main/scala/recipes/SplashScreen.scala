// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** A splash screen: a borderless window in the middle of the screen while
  * the program starts, then the main window.
  */
object SplashScreen:
  def main(args: Array[String]): Unit =
    val main = Window(400, 260, "My program")
    Frame(0, 0, 400, 260, "The program's window")
    main.end()

    val splash = Window(360, 180, "")
    splash.border = false // before show(): no title bar, no close button
    splash.color = Color.rgb(40, 60, 90)
    val title = Frame(0, 40, 360, 60, "My program")
    title.labelSize = 32
    title.labelColor = Color.White
    val note = Frame(0, 100, 360, 30, "Starting...")
    note.labelColor = Color.rgb(200, 210, 230)
    splash.end()
    splash.centerScreen()
    splash.show()

    // The real start-up work would run here, or on a thread (see "Update
    // the GUI from a worker thread"). Then the main window replaces the
    // splash.
    App.addTimeout(1.5) { _ =>
      main.show()
      splash.hide()
    }
    App.run()
