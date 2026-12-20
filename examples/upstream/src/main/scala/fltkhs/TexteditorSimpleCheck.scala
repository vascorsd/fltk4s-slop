package fltkhs

import fltk.*
import harness.Find

/** Checks [[TexteditorSimple]] from outside: 24 lines shown, and the editor
  * edits its buffer (insert, then undo).
  */
object TexteditorSimpleCheck extends harness.Example:
  def source = harness.Source.fltkhsDemos("src/Examples/texteditor-simple.hs", harness.Source.fltk("examples/texteditor-simple.cxx"))
  def run(): Unit = _root_.fltkhs.TexteditorSimple.main(Array.empty)

  override def selfTest(): Unit =
    val edit = Find.all[TextEditor].head
    val buff = edit.buffer.getOrElse(throw AssertionError("no text buffer"))
    assert(buff.countLines(0, buff.length) == 24)
    assert(buff.lineText(buff.lineStart(buff.length - 2)).contains("line 23"))
    // the editor edits the buffer: type at the end, undo it
    edit.insertPosition = buff.length
    edit.insert("line 24\n")
    assert(buff.countLines(0, buff.length) == 25)
    assert(edit.undo())
    assert(buff.countLines(0, buff.length) == 24)
