package rs

import fltk.*
import harness.Find

/** Checks [[Editor]] from outside: the editor's setup; an edit marks the
  * text unsaved, so closing the window asks first (No: stay).
  */
object EditorCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/editor.rs")
  def run(): Unit = _root_.rs.Editor.main(Array.empty)

  /** Runs `pick`; if it opens a dialog (and waits in its loop), answers it
    * with `button` from a timer. The dialog's question, if one was asked.
    */
  private def answering(button: String)(pick: => Unit): Option[String] =
    var question: Option[String] = None
    val t = App.addTimeout(0.1) { _ =>
      if App.modal.isDefined then
        question = Find.widgets.map(_.label).find(_.endsWith("?"))
        Find.widgets.find(_.label == button).foreach(_.doCallback())
    }
    pick
    t.cancel()
    question

  override def selfTest(): Unit =
    val win = Find.window
    val ed  = Find.all[TextEditor].head
    assert(win.label == "Ted", s"title '${win.label}'")
    assert(ed.when == CallbackTrigger.Changed && ed.textFont == Font.Courier && ed.linenumberWidth == 40,
      s"editor when ${ed.when.name}, font ${ed.textFont}, line numbers ${ed.linenumberWidth}")
    // Not checked: the menu (its paths, the red Quit item, Save with no file
    // doing nothing, Quit asking): on macOS FLTK takes the SysMenuBar out of
    // the window into the screen's menu bar, where the API can't find it.
    // typing marks the state unsaved (the editor's callback, trigger Changed):
    // closing the window (its callback runs for FL_CLOSE, an event without
    // data) asks first (No: stay)
    ed.buffer.get.text = "hello"
    ed.insertPosition = 5
    ed.doCallback()
    val asked = answering("&No") { val _ = App.handle(Event.Close, win) }
    assert(asked.contains("Are you sure you want to exit without saving?"), s"close asked $asked")
    assert(App.windows.size == 1 && ed.buffer.get.text == "hello", "the editor changed")
