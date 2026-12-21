package learn.recipes

import fltk.*
import harness.Find

/** A splash screen: at first only the borderless splash is shown; after
  * 1.5 s the main window is, and the splash isn't. The splash is shown again
  * at the end, for the screenshot.
  */
object SplashScreen extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/SplashScreen.scala",
    "I want a splash screen while my program starts",
  )
  def run(): Unit = _root_.recipes.SplashScreen.main(Array.empty)

  override def minSmokeSeconds = 2.5

  private var splash: WindowExt = null

  override def selfTest(): Unit =
    splash = Find.window // the only window shown
    assert(!splash.border && splash.w == 360, s"the splash: border ${splash.border}, ${splash.w} wide")
    assert(Find.widgets.exists(_.label == "Starting..."), "no splash text")
    assert(App.pendingTimeouts == 1, s"${App.pendingTimeouts} timers")

  override def finalCheck(): Unit =
    val main = Find.window
    assert(main.label == "My program" && main.border, s"shown at the end: '${main.label}', border ${main.border}")
    splash.show() // for the screenshot
