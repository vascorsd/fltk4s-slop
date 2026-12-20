package rs

import fltk.*
import harness.Find

/** Checks [[Terminal]] from outside: the startup tests run to their end
  * (their own assertions throw otherwise), then Test1..Test5 are picked from
  * the menu, each changing what the terminal shows.
  */
object TerminalCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/terminal.rs")
  def run(): Unit = _root_.rs.Terminal.main(Array.empty)

  private val StartupDone = "Startup tests complete. Keyboard is live."
  private var startupDone = false
  private var testsRun    = 0

  // Once the startup tests ran (the worker thread hands them to the GUI
  // thread), pick Test1..Test5 from the menu.
  override def selfTest(): Unit =
    val term = Find.all[fltk.Terminal].head
    if !term.text(true).contains(StartupDone) then App.addTimeout(0.05)(_ => selfTest())
    else
      startupDone = true
      val menuBar = Find.all[MenuBar].head
      for i <- 1 to 5 do
        val before = term.text(true)
        Find.pickMenuItem(menuBar, s"Test&$i")
        assert(term.text(true) != before, s"Test$i didn't change the terminal")
        testsRun += 1
      assert(term.text(true).contains(" and all lines below"), "Test5 didn't run to its end")

  override def finalCheck(): Unit =
    assert(startupDone, "startup tests didn't run")
    assert(testsRun == 5, s"$testsRun of 5 menu tests run")
