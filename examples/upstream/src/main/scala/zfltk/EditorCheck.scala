package zfltk

import fltk.*
import harness.Find

/** Checks [[Editor]] from outside: its menus, the red Quit item, New
  * clearing the text and Quit hiding the window. Cut, Copy and Paste use the
  * system clipboard and the file items native dialogs: not run.
  */
object EditorCheck extends harness.Example:
  def source = harness.Source.zfltk("examples/editor.zig")
  def run(): Unit = _root_.zfltk.Editor.main(Array.empty)

  override def selfTest(): Unit =
    val win    = Find.window
    val mymenu = Find.all[MenuBar].head
    val buf    = Find.all[TextEditor].head.buffer.getOrElse(throw AssertionError("no text buffer"))
    def item(path: String) = mymenu.findItem(path).getOrElse(throw AssertionError(s"no menu item '$path'"))
    assert(item("&File/Quit...\t").labelColor == Color.Red)
    // Copy, Cut and Paste use the system clipboard: not run by the test,
    // which must not change the user's clipboard.
    for p <- List("Cut", "Copy", "Paste") do item(s"&Edit/$p...\t")
    buf.text = "some text"
    item("&File/New...\t").doCallback(mymenu)
    assert(buf.text == "")
    item("&File/Quit...\t").doCallback(mymenu)
    assert(!win.shown, "Quit hides the window")
