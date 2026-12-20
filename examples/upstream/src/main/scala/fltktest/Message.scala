// Ported from FLTK `test/message.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/message.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import scala.collection.mutable.ListBuffer
import scala.scalanative.libc.stdio
import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.*

/** FLTK test/message.cxx: the common dialogs one after another (no main
  * window): fl_message, fl_alert, two fl_choice, fl_input and fl_password,
  * printing what each returned.
  */
object Message extends harness.Example:
  def source = harness.Source.fltk("test/message.cxx")

  /** C's `%g` (fl_message formats with printf; Java's %g differs). */
  private def g(d: Double): String = Zone {
    val buf = alloc[CChar](64)
    stdio.snprintf(buf, 64.toCSize, c"%g", d)
    fromCString(buf)
  }

  private val printed = ListBuffer.empty[String]
  private def printf(s: String): Unit = { printed += s; println(s) }

  def run(): Unit =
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

    printf(s"fl_choice returned ${Dialog.choice("Do you really want to continue?", "No", "Yes")}")

    printf(s"fl_choice returned ${Dialog.choice("Choose one of the following:", "choice0", "choice1", "choice2")}")

    var r = Dialog.input("Please enter a string for 'testing':", "this is the default value")
    printf(s"fl_input returned \"${r.getOrElse("NULL")}\"")

    r = Dialog.password("Enter somebody's password:", "")
    printf(s"fl_password returned \"${r.getOrElse("NULL")}\"")

    if selfTesting then checkResults() // smoke mode: finalCheck() can't run, no event loop is left

  // --- self test: a timer answers each dialog as it comes up ---------------

  private val seen = ListBuffer.empty[String]

  /** For each dialog: (start of its message, what to do with its window). */
  private val answers: Seq[(String, WindowExt => Unit)] = Seq(
    "Spelling check sucessful, 1002 errors found with 19.4805% confidence" -> press(0),
    "Quantum fluctuations in the space-time continuum detected,\nyou have 10 seconds to comply." -> press(0),
    "Do you really want to continue?" -> press(1),                           // Yes
    "Choose one of the following:" -> press(2),                              // choice2
    "Please enter a string for 'testing':" -> { w => typeIn(w, "typed in"); press(1)(w) }, // OK
    "Enter somebody's password:" -> press(0)                                 // Cancel
  )

  /** Fl_Message's window: message box, input, icon, then buttons 2, 1, 0. */
  private def press(button: Int)(w: WindowExt): Unit = w.child(5 - button).foreach(_.doCallback())
  private def typeIn(w: WindowExt, s: String): Unit = w.child(1).collect { case i: Input => i.value = s }

  private var selfTesting = false

  override def selfTest(): Unit =
    selfTesting = true
    App.repeat(0.02) { t =>
      App.modal.filter(_.shown).foreach { w =>
        val text = w.child(0).map(_.label).getOrElse("")
        seen += text
        answers.find((start, _) => text.startsWith(start)) match
          case Some((_, act)) => act(w)
          case None           => w.hide()
        if seen.size == answers.size then t.cancel()
      }
    }

  override def finalCheck(): Unit = checkResults() // only reached if a dialog is still up at the deadline

  private def checkResults(): Unit =
    assert(seen.size == answers.size, s"saw ${seen.size} dialogs: ${seen.mkString(" / ")}")
    answers.zip(seen).foreach((a, s) => assert(s.startsWith(a._1), s"dialog '$s', expected '${a._1}'"))
    assert(printed.toList == List(
      "fl_choice returned 1",
      "fl_choice returned 2",
      "fl_input returned \"typed in\"",
      "fl_password returned \"NULL\""), printed.mkString("\n"))
