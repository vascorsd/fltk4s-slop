package rs

import fltk.*
import harness.Find

/** Checks [[Editor2]] from outside: an edit, handled later by the message
  * loop, puts "*" in the title, activates Save and turns Quit red.
  */
object Editor2Check extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/editor2.rs")
  def run(): Unit = _root_.rs.Editor2.main(Array.empty)

  private def menu = Find.all[SysMenuBar].head
  private def ed   = Find.all[TextEditor].head

  override def selfTest(): Unit =
    assert(!menu.findItem("&File/&Save\t").get.active, "Save starts inactive")
    assert(Find.window.label == "RustyEd", s"title '${Find.window.label}'")
    // type: the editor's callback sends Changed
    ed.buffer.get.text = "hello world"
    ed.doCallback()
    assert(Find.window.label == "RustyEd", "messages are handled later, by the loop")
    // (Cut, Copy and Paste aren't run: they use the system clipboard, which a
    // test must not change.)
    for p <- List("Cu&t", "&Copy", "&Paste") do assert(menu.findItem(s"&Edit/$p\t").isDefined, p)

  override def finalCheck(): Unit =
    assert(Find.window.label == "* (Untitled) - RustyEd", s"title '${Find.window.label}'")
    assert(menu.findItem("&File/&Save\t").get.active, "Save active once modified")
    assert(menu.findItem("&File/&Quit\t").get.labelColor == Color.Red)
    assert(ed.buffer.get.text == "hello world", s"buffer '${ed.buffer.get.text}'")
