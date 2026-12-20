package rs

import fltk.*
import harness.Find

/** Checks [[Editor]] from outside: the menu's paths and red Quit item;
  * an edit marks the text unsaved, so Quit asks first; Save with no file
  * does nothing.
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
    val menu = Find.all[SysMenuBar].head
    val ed   = Find.all[TextEditor].head
    // the menu: paths and the red Quit item (cfltk has no shortcut getter)
    val quit = menu.findItem("&File/&Quit\t").getOrElse(throw AssertionError("no Quit item"))
    assert(quit.labelColor == Color.Red, s"quit color ${quit.labelColor.name}")
    assert(menu.findItem("&Edit/&Paste\t").isDefined)
    // typing marks the state unsaved (the editor's callback, trigger Changed):
    // Quit asks first (No: stay)
    ed.buffer.get.text = "hello"
    ed.insertPosition = 5
    ed.doCallback()
    val asked = answering("&No")(Find.pickMenuItem(menu, "&File/&Quit\t"))
    assert(asked.contains("Are you sure you want to exit without saving?"), s"Quit asked $asked")
    // The menu's picked item and its path. (Cut itself isn't run: it uses the
    // system clipboard, which a test must not change.)
    val cut = menu.findItem("&Edit/Cu&t\t").get
    assert(menu.setItem(cut))
    assert(menu.itemPathname().contains("&Edit/Cu&t\t"), s"path ${menu.itemPathname()}")
    // "Save" with no current file does nothing (no dialog, still unsaved)
    val onSave = answering("&No")(Find.pickMenuItem(menu, "&File/&Save\t"))
    assert(onSave.isEmpty && App.modal.isEmpty, s"Save asked $onSave")
    val asked2 = answering("&No")(Find.pickMenuItem(menu, "&File/&Quit\t"))
    assert(asked2.isDefined, "saved without a file")
    assert(App.windows.size == 1 && ed.buffer.get.text == "hello", "the editor changed")
