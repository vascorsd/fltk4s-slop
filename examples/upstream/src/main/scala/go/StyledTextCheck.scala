package go

import fltk.*
import harness.Find

/** Checks [[StyledText]] from outside: the display shows two lines, styled
  * one style per line, one style char per text byte.
  */
object StyledTextCheck extends harness.Example:
  def source = harness.Source.goFltk("examples/styled_text/main.go")
  def run(): Unit = _root_.go.StyledText.main(Array.empty)

  override def selfTest(): Unit =
    val disp = Find.all[TextDisplay].head
    val buf  = disp.buffer.getOrElse(throw AssertionError("no text buffer"))
    val sbuf = disp.styleBuffer.getOrElse(throw AssertionError("no style buffer"))
    assert(buf.text == "Hello\nWorld\n")
    assert(sbuf.text == "AAAAAA" + "BBBBBB", sbuf.text)
    assert(sbuf.length == buf.length, "one style char per text byte")
