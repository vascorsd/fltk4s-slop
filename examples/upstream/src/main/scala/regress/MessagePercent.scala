package regress

import fltk.*

/** Regression: dialog text containing `%` (fltkhs #140). Used as a printf
  * format, `%s`/`%n` read or write through garbage pointers. cfltk formats
  * with "%s", so the text must arrive verbatim (and we must not escape it).
  */
object MessagePercent extends harness.Example:
  def source = harness.Source.regression(
    "dialog text containing %",
    harness.Ref("fltkhs #140: % in dialog text used as a printf format", "https://github.com/deech/fltkhs/issues/140"),
    harness.Ref("cfltk dialogs already format with \"%s\"", harness.Project.Cfltk.url("src/cfl_dialog.cpp#L111-L180")),
    harness.Ref("go-fltk dialogs pass \"%s\" too", harness.Project.GoFltk.url("dialogs.cxx#L6-L13")),
  )

  import DialogDriver.*

  private val text = "100% done: %s %n %d %%"
  private var seen: Seq[String] = Nil

  def run(): Unit =
    val win = Window(300, 100, "percent")
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    def grab(): Unit = seen = descendants(dialog).map(_.label)
    clickLater(Dialog.closeLabel)(grab())
    Dialog.message(text)
    assert(seen.contains(text), s"message shows ${seen.mkString("[", "|", "]")}")

    seen = Nil
    clickLater("OK %s")(grab())
    val r = Dialog.choice(s"$text?", "Cancel %n", "OK %s")
    assert(seen.contains(s"$text?") && r == 1, s"choice shows ${seen.mkString("[", "|", "]")}, returned $r")

    seen = Nil
    clickLater(Dialog.okLabel)(grab())
    val in = Dialog.input("Rate %s:", "50%")
    assert(seen.contains("Rate %s:") && in == Some("50%"), s"input shows $seen, returned $in")
