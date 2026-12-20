package fltkexamples

import fltk.*
import harness.Find

/** Checks [[SimpleTerminal]] from outside: the terminal below the app area
  * takes ANSI escapes, and by the end the first tick (after 0.5 s) is in it:
  * the date from `ctime()` in green, the rest not.
  */
object SimpleTerminalCheck extends harness.Example:
  def source = harness.Source.fltk("examples/simple-terminal.cxx")
  def run(): Unit = _root_.fltkexamples.SimpleTerminal.main(Array.empty)

  private var tty: fltk.Terminal = null

  override def selfTest(): Unit =
    tty = Find.all[fltk.Terminal].head
    assert(tty.ansi && tty.y == 200 && tty.h == 120, s"terminal at ${tty.y}, h ${tty.h}")

  override def finalCheck(): Unit =
    val row = (0 until tty.displayRows).map(tty.u8cDispRow).find(_.text.startsWith("Timer tick: "))
      .getOrElse(throw AssertionError(s"the timer never ticked; the terminal holds:\n${tty.text(true)}"))
    val green = XtermColor.FgGreen
    assert(row.col(12).fgColor == green && row.col(0).fgColor != green, s"colors: ${row.col(0)} ${row.col(12)}")
    // ctime's format: "Thu Dec 20 12:22:55 2026"
    assert(row.text.drop(12).trim.matches("""\w{3} \w{3} [ \d]\d \d\d:\d\d:\d\d \d{4}"""), s"line: ${row.text.trim}")
