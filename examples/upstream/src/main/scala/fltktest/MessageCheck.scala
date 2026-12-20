package fltktest

import java.io.{ByteArrayOutputStream, OutputStream, PrintStream}

import scala.collection.mutable.ListBuffer

import fltk.*

/** Checks [[Message]] from outside: a timer answers each dialog as it comes
  * up, checking its message, and the program prints what each one returned.
  */
object MessageCheck extends harness.Example:
  def source = harness.Source.fltk("test/message.cxx")

  /** What the program prints, kept here and passed on to stdout. */
  private val printed = ByteArrayOutputStream()

  private final class Tee(to: OutputStream) extends OutputStream:
    override def write(b: Int): Unit = { printed.write(b); to.write(b) }
    override def write(b: Array[Byte], off: Int, len: Int): Unit = { printed.write(b, off, len); to.write(b, off, len) }
    override def flush(): Unit = to.flush()

  def run(): Unit =
    val tee = PrintStream(Tee(Console.out), true)
    try Console.withOut(tee)(_root_.fltktest.Message.main(Array.empty))
    finally tee.flush()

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

  override def selfTest(): Unit =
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

  override def finalCheck(): Unit =
    assert(seen.size == answers.size, s"saw ${seen.size} dialogs: ${seen.mkString(" / ")}")
    answers.zip(seen).foreach((a, s) => assert(s.startsWith(a._1), s"dialog '$s', expected '${a._1}'"))
    val lines = printed.toString("UTF-8").linesIterator.filter(_.startsWith("fl_")).toList
    assert(lines == List(
      "fl_choice returned 1",
      "fl_choice returned 2",
      "fl_input returned \"typed in\"",
      "fl_password returned \"NULL\""), lines.mkString("\n"))
