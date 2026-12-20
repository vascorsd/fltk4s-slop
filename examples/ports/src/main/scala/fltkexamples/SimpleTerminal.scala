// Ported from FLTK `examples/simple-terminal.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/simple-terminal.cxx
//   Copyright 2017 Greg Ercolano. Copyright 1998-2016 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkexamples

import scala.scalanative.posix.time.{ctime, time, time_t}
import scala.scalanative.unsafe.*

import fltk.*

/** FLTK examples/simple-terminal.cxx: an app area with a Terminal below it
  * for status messages; a timer appends the date and time, in green (ANSI
  * escapes), every 2 seconds.
  *
  * `G_tty->printf(...)` is `append` of a formatted string; the date comes
  * from C's `ctime()`, as in the original.
  */
object SimpleTerminal:
  private val TerminalHeight = 120

  // Globals
  private var gTty: fltk.Terminal = null

  private def now(): String = Zone {
    val lt = alloc[time_t]()
    !lt = time(null)
    fromCString(ctime(lt))
  }

  // Append a date/time message to the terminal every 2 seconds
  private def tickCb(t: Timeout): Unit =
    gTty.append(s"Timer tick: \u001b[32m${now()}\u001b[0m\n")
    t.repeat(2.0)

  def main(args: Array[String]): Unit =
    val gWin = DoubleWindow(500, 200 + TerminalHeight, "Your App")
    gWin.begin()

    val gBox = Frame(0, 0, gWin.w, 200,
      "Your app GUI in this area.\n\n" +
      "Your app's debugging output in tty below")

    // Add simple terminal to bottom of app window for scrolling history of status messages.
    gTty = fltk.Terminal(0, 200, gWin.w, TerminalHeight)
    gTty.ansi = true // enable use of "\033[32m"

    gWin.end()
    gWin.resizable(gWin)
    gWin.show()
    App.addTimeout(0.5)(tickCb)
    App.run()
