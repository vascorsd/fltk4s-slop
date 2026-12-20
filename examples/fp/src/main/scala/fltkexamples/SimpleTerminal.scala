// Ported from FLTK `examples/simple-terminal.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/simple-terminal.cxx
//   Copyright 2017 Greg Ercolano. Copyright 1998-2016 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltkexamples/SimpleTerminal.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltkexamples

import cats.effect.{IO, Ref, Resource}
import fs2.Stream
import scala.concurrent.duration.*
import scala.scalanative.posix.time.{ctime, time, time_t}
import scala.scalanative.unsafe.*

import fltk.effect.*
import fltk.XtermColor
import harness.Check

/** FLTK examples/simple-terminal.cxx: an app area with a Terminal below it
  * for status messages; a timer stream appends the date and time, in green
  * (ANSI escapes), every 2 seconds (the first after 0.5 s, as in the
  * original). The date comes from C's `ctime()`, as in the original.
  */
object SimpleTerminal extends harness.FpExample:
  def name    = "fltkexamples/simple_terminal"
  def mirrors = Some("examples/upstream/src/main/scala/fltkexamples/SimpleTerminal.scala")

  private val TerminalHeight = 120

  /** `ctime()` of now. GUI thread only, as in the core version: ctime's
    * result is a static buffer, shared by every thread that calls it.
    */
  private def now(): String = Zone {
    val lt = alloc[time_t]()
    !lt = time(null)
    fromCString(ctime(lt))
  }

  final case class Ui(win: Widget[fltk.DoubleWindow], tty: Widget[fltk.Terminal], ticks: Ref[IO, Int], logic: IO[Nothing])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      win   <- gui.window(fltk.DoubleWindow(500, 200 + TerminalHeight, "Your App"))
      _     <- win.frame(0, 0, 500, 200, "Your app GUI in this area.\n\n" + "Your app's debugging output in tty below")
      // Add simple terminal to bottom of app window for scrolling history of status messages.
      tty   <- win.child { val t = fltk.Terminal(0, 200, 500, TerminalHeight); t.ansi = true; t } // enable use of "\033[32m"
      _     <- Resource.eval(win.exec(w => w.resizable(w)) >> win.show)
      ticks <- Resource.eval(Ref[IO].of(0))
      // Append a date/time message to the terminal every 2 seconds
      logic <- harness.Logic(
                 (Stream.sleep[IO](0.5.seconds) ++ Stream.fixedRate[IO](2.seconds))
                   .evalMap(_ => tty.exec(_.append(s"Timer tick: \u001b[32m${now()}\u001b[0m\n")) >> ticks.update(_ + 1))
                   .compile
                   .drain
               )
    yield Ui(win, tty, ticks, logic)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.logic).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    val date = """\w{3} \w{3} [ \d]\d \d\d:\d\d:\d\d \d{4}"""
    for
      _ <- tty.exec(t => assert(t.ansi && t.y == 200 && t.h == TerminalHeight, s"terminal at ${t.y}, h ${t.h}"))
      n <- gui.exec(now())
      _ <- Check(n.matches(date + "\n"), s"ctime: $n")
      // The first tick (after 0.5 s) is in the terminal: the date in green, the rest not.
      // (The core version checks this in finalCheck, at the smoke deadline.)
      _ <- Check.eventually(ticks.get.flatMap(n => Check(n >= 1, "the timer never ticked")))
      _ <- tty.exec { t =>
             val row = (0 until t.displayRows).map(t.u8cDispRow).find(_.text.startsWith("Timer tick: "))
               .getOrElse(throw AssertionError(s"no tick line in:\n${t.text(true)}"))
             val green = XtermColor.FgGreen
             assert(row.col(12).fgColor == green && row.col(0).fgColor != green, s"colors: ${row.col(0)} ${row.col(12)}")
             assert(row.text.drop(12).trim.matches(date), s"line: ${row.text.trim}")
           }
    yield ()
