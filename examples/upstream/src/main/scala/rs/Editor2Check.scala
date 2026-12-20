package rs

import fltk.*
import harness.Find

/** Checks [[Editor2]] from outside: an edit, handled later by the message
  * loop, puts "*" in the title.
  */
object Editor2Check extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/editor2.rs")
  def run(): Unit = _root_.rs.Editor2.main(Array.empty)

  private def ed = Find.all[TextEditor].head

  override def selfTest(): Unit =
    assert(Find.window.label == "RustyEd", s"title '${Find.window.label}'")
    assert(ed.when == CallbackTrigger.Changed && ed.textFont == Font.Courier && ed.linenumberWidth == 32,
      s"editor when ${ed.when.name}, font ${ed.textFont}, line numbers ${ed.linenumberWidth}")
    // Not checked: the menu (its paths, Save inactive until an edit, then
    // active, Quit turning red): on macOS FLTK takes the SysMenuBar out of the
    // window into the screen's menu bar, where the API can't find it.
    // type: the editor's callback sends Changed
    ed.buffer.get.text = "hello world"
    ed.doCallback()
    assert(Find.window.label == "RustyEd", "messages are handled later, by the loop")

  override def finalCheck(): Unit =
    assert(Find.window.label == "* (Untitled) - RustyEd", s"title '${Find.window.label}'")
    assert(ed.buffer.get.text == "hello world", s"buffer '${ed.buffer.get.text}'")
