package go

import java.nio.file.Files

import fltk.*
import harness.Find

/** Checks [[TextEditor]] from outside, answering its file choosers as a user
  * would, with files in a temp dir: Save with no file name asks for one,
  * Save writes only changed text, a failed write keeps the text changed, and
  * Open loads a file and clears the changed flag.
  */
object TextEditorCheck extends harness.Example:
  def source = harness.Source.goFltk("examples/texteditor/main.go")
  def run(): Unit = Find.keepingOutput(_root_.go.TextEditor.main(Array.empty))

  private var problems = List.empty[String]

  /** Answers the file chooser titled `title` that the next step shows: types
    * `path` in its file name field and presses OK (Fl_File_Chooser's
    * `cb_okButton` hides it; `value()` is then the field's text, see
    * src/Fl_File_Chooser2.cxx). The step blocks in the chooser's event loop,
    * where this timer runs.
    */
  private def answerChooser(title: String, path: String): Unit =
    App.addTimeout(0.1) { _ =>
      try
        assert(App.windows.exists(_.label == title), s"no '$title' chooser in ${App.windows.map(_.label)}")
        Find.all[FileInput].head.value = path
        Find.labelled[ReturnButton]("OK").doCallback()
      catch case e: (Exception | AssertionError) =>
        problems ::= e.toString
        App.windows.filter(_.label == title).foreach(_.hide())
    }

  override def selfTest(): Unit =
    val menu   = Find.all[MenuBar].head
    val editor = Find.all[fltk.TextEditor].head
    val buf    = editor.buffer.getOrElse(throw AssertionError("no text buffer"))
    def pick(path: String): Unit =
      menu.findItem(path).getOrElse(throw AssertionError(s"no menu item '$path'")).doCallback(menu)
      assert(problems.isEmpty, problems.reverse.mkString("; "))
    def edit(text: String): Unit = { buf.text = text; editor.doCallback() } // what typing does
    val SaveAs = "Enter/Select file name"
    val Open   = "Open text file"

    assert(menu.findItem("File/&Open").isDefined && menu.findItem("Help/&About").isDefined)
    assert(menu.mode(menu.findIndex("File")).has(MenuFlag.Submenu))
    val dir = Files.createTempDirectory("go-texteditor")
    val f   = dir.resolve("text.txt")
    try
      // changed text, no file name yet: Save asks for one, then writes it
      edit("hello")
      answerChooser(SaveAs, f.toString)
      pick("File/&Save")
      assert(Files.exists(f) && Files.readString(f) == "hello", "Save As didn't write the text")
      // saved: Save has nothing to write
      Files.delete(f)
      pick("File/&Save")
      assert(!Files.exists(f), "Save wrote unchanged text")
      // a file that can't be written (its directory doesn't exist): the error
      // is printed, and the text stays changed and keeps its file name
      edit("changed")
      val missing = dir.resolve("missing").resolve("x.txt")
      val before  = Find.printed.size
      answerChooser(SaveAs, missing.toString)
      pick("File/Save &As")
      assert(!Files.exists(missing) && Find.printed.size > before, s"write error not printed: ${Find.printed}")
      pick("File/&Save")
      assert(Files.exists(f) && Files.readString(f) == "changed", "the text didn't stay changed after a failed write")
      // opening a file loads it and clears the changed flag: Save writes nothing
      Files.writeString(f, "hello")
      answerChooser(Open, f.toString)
      pick("File/&Open")
      assert(buf.text == "hello", s"opened '${buf.text}'")
      Files.writeString(f, "other")
      pick("File/&Save")
      assert(Files.readString(f) == "other", "Save after Open wrote unchanged text")
    finally
      Files.deleteIfExists(f)
      Files.deleteIfExists(dir)
