// Ported from fltkhs-demos `src/Examples/texteditor-simple.hs`
//   https://github.com/deech/fltkhs-demos/blob/64ed6dfd281d309535ea94d6396c0260395b37d0/src/Examples/texteditor-simple.hs
//   Copyright (c) 2015 Aditya Siram. MIT: examples/upstream/licenses/fltkhs-demos-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkhs

import fltk.*

/** fltkhs-demos src/Examples/texteditor-simple.hs: a text editor showing 24
  * lines of text.
  */
object TexteditorSimple extends harness.Example:
  def source = harness.Source.fltkhsDemos("src/Examples/texteditor-simple.hs")

  private var edit: TextEditor = null
  private var buff: TextBuffer = null

  def run(): Unit =
    val win = DoubleWindow(640, 480, "Simple Fl_Text_Editor")
    buff = TextBuffer()
    edit = TextEditor(20, 20, 640 - 40, 480 - 40)
    edit.setBuffer(buff)
    win.end()
    win.show()
    buff.text = (0 to 23).map(i => s"line $i\n").mkString
    App.run()

  override def selfTest(): Unit =
    assert(buff.countLines(0, buff.length) == 24)
    assert(buff.lineText(buff.lineStart(buff.length - 2)).contains("line 23"))
    // the editor edits the buffer: type at the end, undo it
    edit.insertPosition = buff.length
    edit.insert("line 24\n")
    assert(buff.countLines(0, buff.length) == 25)
    assert(edit.undo())
    assert(buff.countLines(0, buff.length) == 24)
