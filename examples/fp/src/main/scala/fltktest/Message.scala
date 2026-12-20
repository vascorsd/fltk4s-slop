// Ported from FLTK `test/message.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/message.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/Message.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Ref, Resource}
import scala.concurrent.duration.*
import scala.scalanative.libc.stdio
import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import cats.syntax.all.*

import fltk.effect.*
import fltk.{App, Dialog, WindowExt}
import harness.Check

/** FLTK test/message.cxx: the common dialogs one after another (no main
  * window): fl_message, fl_alert, two fl_choice, fl_input and fl_password,
  * printing what each returned. The program is one IO: a sequence of
  * `gui.modal` dialogs; it ends when the last one is answered.
  */
object Message extends harness.FpExample:
  def name    = "fltktest/message"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/Message.scala")

  /** C's `%g` (fl_message formats with printf; Java's %g differs). */
  private def g(d: Double): String = Zone {
    val buf = alloc[CChar](64)
    stdio.snprintf(buf, 64.toCSize, c"%g", d)
    fromCString(buf)
  }

  /** The program: shows the dialogs, gives the lines it printed. */
  def program(gui: Gui): IO[List[String]] =
    def printf(out: Ref[IO, List[String]], s: String) = out.update(_ :+ s) >> IO.println(s)
    for
      out <- Ref[IO].of(List.empty[String])
      _ <- gui.exec {
             // Fl::scheme(NULL): the default, or $FLTK_SCHEME. A deliberate raw call:
             // App.setScheme takes a named Scheme and has no "default" to pass.
             fltk.sys.fl.Fl_set_scheme(null)
             // (Fl::args(argc, argv): no command line here)
             App.getSystemColors()
           }
      _ <- gui.message(s"Spelling check sucessful, ${1002} errors found with ${g(100 * (15 / 77.0))}% confidence")
      _ <- gui.alert("Quantum fluctuations in the space-time continuum detected,\n" +
             s"you have ${g(10.0)} seconds to comply.\n\n" +
             "\"In physics, spacetime is any mathematical model that combines\n" +
             "space and time into a single construct called the space-time\n" +
             "continuum. Spacetime is usually interpreted with space being\n" +
             "three-dimensional and time playing the role of the\n" +
             "fourth dimension.\" - Wikipedia")
      c <- gui.choice("Do you really want to continue?", "No", "Yes")
      _ <- printf(out, s"fl_choice returned $c")
      c <- gui.choice("Choose one of the following:", "choice0", "choice1", "choice2")
      _ <- printf(out, s"fl_choice returned $c")
      r <- gui.prompt("Please enter a string for 'testing':", "this is the default value")
      _ <- printf(out, s"fl_input returned \"${r.getOrElse("NULL")}\"")
      r <- gui.modal(Dialog.password("Enter somebody's password:", ""))
      _ <- printf(out, s"fl_password returned \"${r.getOrElse("NULL")}\"")
      lines <- out.get
    yield lines

  final case class Ui(done: IO[List[String]])

  def ui(gui: Gui): Resource[IO, Ui] =
    program(gui).background.map(o => Ui(o.flatMap(_.embedNever)))

  def awaitDone(ui: Ui): IO[Unit] = ui.done.void

  // --- self test: a fiber answers each dialog as it comes up ----------------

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
  private def typeIn(w: WindowExt, s: String): Unit = w.child(1).collect { case i: fltk.Input => i.value = s }

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    // every 20 ms: answer the dialog that is up, if any; the texts seen
    def answer(seen: List[String]): IO[List[String]] =
      if seen.size == answers.size then IO.pure(seen)
      else
        gui.exec {
          App.modal.filter(_.shown).map { w =>
            val text = w.child(0).map(_.label).getOrElse("")
            answers.find((start, _) => text.startsWith(start)) match
              case Some((_, act)) => act(w)
              case None           => w.hide()
            text
          }
        }.flatMap {
          case Some(text) => answer(seen :+ text)
          case None       => IO.sleep(20.millis) >> answer(seen)
        }
    for
      seen    <- answer(Nil).timeout(20.seconds)
      printed <- ui.done.timeout(10.seconds)
      _ <- Check(seen.size == answers.size, s"saw ${seen.size} dialogs: ${seen.mkString(" / ")}")
      _ <- answers.zip(seen).toList.traverse_((a, s) => Check(s.startsWith(a._1), s"dialog '$s', expected '${a._1}'"))
      _ <- Check(printed == List(
             "fl_choice returned 1",
             "fl_choice returned 2",
             "fl_input returned \"typed in\"",
             "fl_password returned \"NULL\""), printed.mkString("\n"))
    yield ()
