// Ported from FLTK `test/message.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/message.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import scala.scalanative.libc.stdio
import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.*

/** FLTK test/message.cxx: the common dialogs one after another (no main
  * window): fl_message, fl_alert, two fl_choice, fl_input and fl_password,
  * printing what each returned.
  */
object Message:
  /** C's `%g` (fl_message formats with printf; Java's %g differs). */
  private def g(d: Double): String = Zone {
    val buf = alloc[CChar](64)
    stdio.snprintf(buf, 64.toCSize, c"%g", d)
    fromCString(buf)
  }

  def main(args: Array[String]): Unit =
    // Fl::scheme(NULL): the default, or $FLTK_SCHEME. A deliberate raw call:
    // App.setScheme takes a named Scheme and has no "default" to pass.
    fltk.sys.fl.Fl_set_scheme(null)
    // (Fl::args(argc, argv): no command line here)
    App.getSystemColors()

    Dialog.message(s"Spelling check sucessful, ${1002} errors found with ${g(100 * (15 / 77.0))}% confidence")

    Dialog.alert("Quantum fluctuations in the space-time continuum detected,\n" +
      s"you have ${g(10.0)} seconds to comply.\n\n" +
      "\"In physics, spacetime is any mathematical model that combines\n" +
      "space and time into a single construct called the space-time\n" +
      "continuum. Spacetime is usually interpreted with space being\n" +
      "three-dimensional and time playing the role of the\n" +
      "fourth dimension.\" - Wikipedia")

    println(s"fl_choice returned ${Dialog.choice("Do you really want to continue?", "No", "Yes")}")

    println(s"fl_choice returned ${Dialog.choice("Choose one of the following:", "choice0", "choice1", "choice2")}")

    var r = Dialog.input("Please enter a string for 'testing':", "this is the default value")
    println(s"fl_input returned \"${r.getOrElse("NULL")}\"")

    r = Dialog.password("Enter somebody's password:", "")
    println(s"fl_password returned \"${r.getOrElse("NULL")}\"")
