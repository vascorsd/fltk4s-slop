// Ported from fltk-rs `fltk/examples/terminal.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/terminal.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/Terminal.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Ref, Resource}
import cats.syntax.all.*

import fltk.*
import fltk.effect.{Gui, Widget as EWidget, closeRequested, subscribeHandledEvents}
import harness.{Check, Logic}

/** fltk-rs examples/terminal.rs: the test program of the Terminal wrapper
  * (by Jonathan Griffitts): startup tests, then five more sets of tests on
  * the menu items Test1..Test5 (Alt-1..Alt-5).
  *
  * The tests themselves are GUI-thread code on the widget, the same as in
  * the core version (with the same differences from the original: `text(true)`
  * is checked for its prefix and trailing blank lines, `pwidth` is printed).
  * The program around them is fp: the startup tests run as one GUI step once
  * the window is up, the menu bar's picks are a stream running the chosen
  * test, the keys the terminal takes are a stream appended to it (handled
  * once the startup tests ran: the original installs its key handler at
  * their end), and the startup and test counts are the program's state.
  *
  * Deviation: the window is centered on the screen. Upstream places it at
  * x = 2285, which is off-screen unless there is a second display.
  */
object Terminal extends harness.FpExample:
  def name    = "rs/terminal"
  def mirrors = Some("examples/upstream/src/main/scala/rs/Terminal.scala")

  import TerminalTests.{WinWidth, WinHeight}

  final case class Ui(
      win: EWidget[fltk.Window],
      menuBar: EWidget[MenuBar],
      startupDone: IO[Unit],
      testsRun: Ref[IO, Int],
      failed: IO[Nothing]
  )

  private val tests = TerminalTests.menuTests

  /** What a key does in the terminal (decided when it's pressed). */
  private enum KeyIn:
    case Ctrl(text: String)  // a control keystroke: appended as UTF-8
    case Plain(text: String) // a normal printable keystroke

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      built   <- PortKit.built(gui) {
                   val mainWin = Window(2285, 180, WinWidth, WinHeight, "FLTK/Terminal Rust wrapper test")
                   mainWin.centerScreen() // upstream's x = 2285 is off-screen on one display
                   mainWin.typeCode = WindowType.Double.code
                   mainWin.makeResizable(true)
                   val menuBar = MenuBar(0, 0, WinWidth, 30)
                   val term = fltk.Terminal(0, 30, WinWidth, WinHeight - 30)
                   term.label = "term"
                   mainWin.resizable(term)
                   term.labelType = LabelType.None
                   for n <- tests.indices do
                     val idx = menuBar.addChoice(s"Test&${n + 1}")
                     menuBar.at(idx).get.setShortcut(Shortcut.Alt | ('1' + n).toChar) // Alt-1 .. Alt-5 (upstream: 0x80031 + n)
                   mainWin.end()
                   (mainWin, (gui.wrap(menuBar), gui.wrap(term)))
                 }
      (win, (menuBar, term)) = built
      _        <- Resource.eval(win.show)
      // a pick runs the item's test (the items have no callback of their own)
      picks    <- menuBar.subscribeCallbacks(m => m.value)
      testsRun <- Resource.eval(Ref[IO].of(0))
      started  <- Resource.eval(cats.effect.Deferred[IO, Unit])
      // Keyboard handler: ESC and the rest go on to FLTK
      keys     <- term.subscribeHandledEvents { (_, e) =>
                    if e.event != Event.KeyDown || e.key == Key.Escape || App.eventLength != 1 then None
                    else if App.eventCtrl then Some(KeyIn.Ctrl(e.text))
                    else if !App.eventAlt then Some(KeyIn.Plain(e.text))
                    else None
                  }(_ => true)
      startup   = IO.println("Startup tests\n") >> term.exec(TerminalTests.startupTests(_, _ => ())) >> started.complete(()).void
      typing    = keys.foreach {
                    case KeyIn.Ctrl(t)  => term.exec(_.appendUtf8(t))
                    case KeyIn.Plain(t) => term.exec { x => x.takeFocus(); x.append(t) }
                  }
      menuTests = picks.foreach { i =>
                    IO.whenA(i >= 0 && i < tests.size)(term.exec(tests(i)) >> testsRun.update(_ + 1))
                  }
      failed   <- Logic(startup >> typing.merge(menuTests).compile.drain)
    yield Ui(win, menuBar, started.get, testsRun, failed)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.failed).void

  // Smoke test: once the startup tests ran, pick Test1..Test5 from the menu.
  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      _ <- IO.race(startupDone, failed).timeout(scala.concurrent.duration.DurationInt(10).seconds)
      _ <- (0 until 5).toList.traverse_ { i =>
             menuBar.exec { m =>
               val idx = m.findIndex(s"Test&${i + 1}")
               assert(idx >= 0, s"no Test${i + 1}")
               m.setValue(idx)
               m.doCallback()
             }
           }
      // the core version checks this at the deadline
      _ <- Check.eventually(IO.race(testsRun.get, failed).flatMap(n => Check(n == Left(5), s"menu tests run: $n")))
    yield ()
