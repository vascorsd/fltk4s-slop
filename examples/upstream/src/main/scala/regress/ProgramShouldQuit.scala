package regress

import fltk.*

/** `App.runUntilQuit` kept running after macOS Quit (Cmd-Q): Quit closes the
  * windows and sets `Fl::program_should_quit(1)`, which FLTK's recommended
  * loop checks and ours didn't. The test sets the flag the way Quit does
  * (without sending a real Cmd-Q to the desktop) and checks the loop returns.
  */
object ProgramShouldQuit extends harness.Example:
  def source = harness.Source.regression(
    "runUntilQuit returns when FLTK's program_should_quit flag is set (macOS Quit)",
    harness.Ref("Fl_cocoa.mm: Quit sets program_should_quit", harness.Project.Fltk.url("src/Fl_cocoa.mm")),
  )

  // The harness ends the loop with App.quit() at its deadline; that must come
  // well after the flag, or the harness, not the flag, would end the loop.
  override def minSmokeSeconds = 3.0

  @volatile private var setAt    = 0L
  @volatile private var returned = 0L

  def run(): Unit =
    val win = Window(260, 60, "program should quit")
    win.end()
    win.show()
    App.runUntilQuit()
    returned = System.nanoTime()
    App.programShouldQuit(false) // don't leave it set for whatever runs next

  override def selfTest(): Unit =
    // What Quit does: close the windows, then set the flag.
    App.windows.foreach(_.hide())
    App.programShouldQuit(true)
    setAt = System.nanoTime()
    App.awake()

  override def finalCheck(): Unit =
    assert(setAt != 0, "the flag was never set")
    assert(returned != 0, "runUntilQuit didn't return when the flag was set (only the harness's quit ended it)")
    assert(returned - setAt < 500_000_000L, s"runUntilQuit returned ${(returned - setAt) / 1000000} ms after the flag was set")
