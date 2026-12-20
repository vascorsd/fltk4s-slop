// Ported from fltk-rs `fltk/examples/terminal.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/terminal.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/terminal.rs: the test program of the Terminal wrapper
  * (by Jonathan Griffitts): startup tests, then five more sets of tests on
  * the menu items Test1..Test5 (Alt-1..Alt-5).
  *
  * Differences: widgets are GUI-thread only here, so the worker thread hands
  * the startup tests to the GUI thread with `App.execute`. `text(true)` is
  * checked for its prefix and trailing blank lines, not an exact count of
  * them (that depends on the font height). `pwidth` is printed, not checked
  * against 9 px (font dependent).
  *
  * Deviation: the window is centered on the screen. Upstream places it at
  * x = 2285, which is off-screen unless there is a second display.
  */
object Terminal extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/terminal.rs")

  import TerminalTests.{WinWidth, WinHeight, assertEq}

  private var term: fltk.Terminal  = null
  private var menuBar: MenuBar = null
  @volatile private var startupDone = false
  private var testsRun = 0

  def run(): Unit =
    val mainWin = Window(2285, 180, WinWidth, WinHeight, "FLTK/Terminal Rust wrapper test")
    mainWin.centerScreen() // upstream's x = 2285 is off-screen on one display
    mainWin.typeCode = WindowType.Double.code
    mainWin.makeResizable(true)

    menuBar = MenuBar(0, 0, WinWidth, 30)

    term = fltk.Terminal(0, 30, WinWidth, WinHeight - 30)
    term.label = "term"
    mainWin.resizable(term)
    term.labelType = LabelType.None

    for (test, n) <- TerminalTests.menuTests.zipWithIndex do
      val idx  = menuBar.addChoice(s"Test&${n + 1}")
      val item = menuBar.at(idx).get
      item.setCallback { _ => test(term); testsRun += 1 }
      item.setShortcut(Shortcut.Alt | ('1' + n).toChar) // Alt-1 .. Alt-5 (upstream: 0x80031 + n)


    mainWin.end()
    mainWin.show()

    // Worker thread that drives the startup tests (on the GUI thread)
    Thread(() => App.execute(() => startupTests(term)), "startup-tests").start()

    App.run()

  private def startupTests(term: fltk.Terminal): Unit =
    TerminalTests.startupTests(term, installKeys)
    startupDone = true

  private def installKeys(term: fltk.Terminal): Unit =
    // Keyboard handler
    term.handle { (term, e) =>
      e match
        // false to let FLTK handle ESC. true to hide ESC
        case Event.KeyDown if App.eventKey == Key.Escape => false
        case Event.KeyDown if App.eventLength == 1 && App.eventCtrl =>
          // We handle control keystroke
          term.appendUtf8(App.eventText)
          true
        case Event.KeyDown if App.eventLength == 1 && !App.eventAlt =>
          // We handle normal printable keystroke
          term.takeFocus()
          term.append(App.eventText)
          true
        case _ => false // Let FLTK handle everything else
    }

  // Smoke test: once the startup tests ran, pick Test1..Test5 from the menu.
  override def selfTest(): Unit =
    if !startupDone then App.addTimeout(0.05)(_ => selfTest())
    else
      for i <- 0 until 5 do
        val idx = menuBar.findIndex(s"Test&${i + 1}")
        assert(idx >= 0, s"no Test${i + 1}")
        menuBar.at(idx).get.doCallback(menuBar)

  override def finalCheck(): Unit =
    assert(startupDone, "startup tests didn't run")
    assertEq(testsRun, 5, "menu tests run")
