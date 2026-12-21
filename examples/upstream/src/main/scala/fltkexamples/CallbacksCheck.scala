package fltkexamples

import scala.collection.mutable.ListBuffer

import fltk.*
import harness.Find

/** Checks [[Callbacks]] from outside: each of the nine buttons shows a
  * message with its own parameters (method buttons made by the same
  * function keep separate ones). A timer reads each message and closes it.
  */
object CallbacksCheck extends harness.Example:
  def source = harness.Source.fltk("examples/callbacks.cxx")
  def run(): Unit = _root_.fltkexamples.Callbacks.main(Array.empty)

  override def selfTest(): Unit =
    val seen = ListBuffer.empty[String]
    val closer = App.repeat(0.02) { _ =>
      App.modal.filter(_.shown).foreach { w =>
        seen += w.child(0).map(_.label).getOrElse("")
        w.hide()
      }
    }
    // Left to right, top to bottom; each press waits in the dialog's loop.
    val buttons = Find.all[Button].sortBy(b => (b.x, b.y))
    assert(buttons.size == 9, s"${buttons.size} buttons")
    buttons.foreach(_.doCallback())
    closer.cancel()
    val win = _root_.fltkexamples.Callbacks.window
    val expected = List(
      "Hello with 0 arguments",
      "Hello with 2 arguments,\n\"FLTK\" and '2'",
      "Hello with 4 arguments:\n1 2 3 4",
      "MyButton has the id 1\nand was called with the custom parameters\n1, 2, and 3.",
      "MyButton has the id 2\nand was called with the custom parameters\n5, 6, and 7.",
      "MyButton has the id 3\nand was called with the custom parameters\n6, 7, and 8.",
      "Inline callback with 0 args.",
      "We received the message FLTK with 2!",
    )
    assert(seen.size == 9 && seen.take(8) == expected, s"messages: ${seen.mkString(" | ")}")
    val last = seen(8)
    assert(last.startsWith("The main window was at\n") && last.contains(", w:580, h:120\nwhen the callback was created") &&
      last.endsWith(s"and is now at x:${win.x}, y:${win.y}"), last)
