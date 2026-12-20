package fltkexamples

import fltk.*
import harness.Find

/** Checks [[TexteditorWithDynamicColors]] from outside, through the editor's
  * text and style buffers: digits get their colors as text is inserted, the
  * style buffer keeps the text's length on deletes, a replacement isn't
  * colored (as in the original), and a two-byte character gets two style
  * bytes.
  */
object TexteditorWithDynamicColorsCheck extends harness.Example:
  def source = harness.Source.fltk("examples/texteditor-with-dynamic-colors.cxx")
  def run(): Unit = _root_.fltkexamples.TexteditorWithDynamicColors.main(Array.empty)

  private def styles(s: String): String =
    s.map(c => if "01234".contains(c) then 'B' else if "56789".contains(c) then 'C' else 'A')

  override def selfTest(): Unit =
    val editor = Find.all[TextEditor].head
    val t      = editor.buffer.getOrElse(throw AssertionError("no text buffer"))
    val s      = editor.styleBuffer.getOrElse(throw AssertionError("no style buffer"))
    assert(s.text == styles(t.text), s"styles don't follow the text:\n${s.text}")
    assert(s.text.contains("BBBBBCCCCC"), "0123456789 not colored")
    // typing at the end, through the editor
    editor.insertPosition = t.length
    editor.insert("a7 b2")
    assert(s.text.endsWith("ACAAB") && s.length == t.length, s"typed: ${s.text.takeRight(5)}")
    // deleting keeps the style buffer the same length
    t.remove(t.length - 2, t.length)
    assert(t.text.endsWith("a7 ") && s.text.endsWith("ACA"), s"after delete: ${s.text.takeRight(3)}")
    assert(s.length == t.length && s.text == styles(t.text), s"after delete:\n${s.text}")
    // a replacement isn't colored: "99" over "0123" keeps the styles of "23"
    val at = t.text.indexOf("0123")
    t.replace(at, at + 4, "99")
    assert(s.length == t.length, s"lengths ${s.length} vs ${t.length}")
    assert(s.textRange(at, at + 2).contains("BB"), s"replaced styles ${s.textRange(at, at + 2)}")
    // a two-byte character gets two style bytes: the digit after it is still colored
    editor.insertPosition = t.length
    editor.insert("é7")
    assert(s.length == t.length, s"lengths ${s.length} vs ${t.length}")
    assert(s.text.endsWith("AAC"), s"styles of é7: ${s.text.takeRight(3)}")
