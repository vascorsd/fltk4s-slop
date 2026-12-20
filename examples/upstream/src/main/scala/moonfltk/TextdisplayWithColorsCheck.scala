package moonfltk

import fltk.*
import harness.Find

/** Checks [[TextdisplayWithColors]] from outside: eight lines, one style
  * char per text byte, and the "Blu" line styled D (blue).
  */
object TextdisplayWithColorsCheck extends harness.Example:
  def source = harness.Source.moonFltk("examples/fltk/textdisplay-with-colors.lua", harness.Source.fltk("examples/textdisplay-with-colors.cxx"))
  def run(): Unit = _root_.moonfltk.TextdisplayWithColors.main(Array.empty)

  override def selfTest(): Unit =
    val disp  = Find.all[TextDisplay].head
    val tbuff = disp.buffer.getOrElse(throw AssertionError("no text buffer"))
    val sbuff = disp.styleBuffer.getOrElse(throw AssertionError("no style buffer"))
    assert(tbuff.length == sbuff.length)
    assert(disp.countLines(0, tbuff.length, true) == 8)
    // the style of line 4 ("Blu") is D
    val l4 = tbuff.lineStart(tbuff.length - 1) - 4 * 11
    assert(tbuff.textRange(l4, l4 + 3).contains("Blu"), tbuff.textRange(l4, l4 + 3))
    assert(sbuff.textRange(l4, l4 + 3).contains("DDD"))
