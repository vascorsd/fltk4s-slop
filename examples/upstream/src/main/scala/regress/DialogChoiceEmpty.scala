package regress

import fltk.*

/** Drives FLTK's modal message boxes from code: finds the dialog window and
  * its widgets, and clicks a button (its own C callback records the answer
  * and hides the dialog).
  */
private[regress] object DialogDriver:
  def descendants(w: Widget): Seq[Widget] = w match
    case g: GroupExt => g.children.flatMap(c => c +: descendants(c))
    case _           => Nil

  def dialog: WindowExt = App.modal.getOrElse(throw AssertionError("no modal dialog shown"))

  def visibleButtons: Seq[Widget] =
    descendants(dialog).filter(c => c.isInstanceOf[ButtonExt] && c.visible)

  /** After `delay`, from inside the dialog's own loop: check, then click `label`. */
  def clickLater(label: String, delay: Double = 0.05)(check: => Unit): Unit =
    App.addTimeout(delay) { _ =>
      try check
      finally
        visibleButtons.find(_.label == label) match
          case Some(b) => b.doCallback()
          case None    => dialog.hide() // don't hang the test; the caller's assert fails
    }

/** Regression: `Fl_choice*` (cfltk 1.5.24) calls `strlen(b2)`, so a missing
  * third button must be passed as "" (NULL crashes, research report §1/§345).
  * Also checks the answers: the clicked index, and that "" really hides the
  * third button.
  */
object DialogChoiceEmpty extends harness.Example:
  def source = harness.Source.regression(
    "Fl_choice with an empty third button",
    harness.Ref("cfltk Fl_choice*: strlen(b2) on the third button", harness.Project.Cfltk.url("src/cfl_dialog.cpp#L127-L169")),
    harness.Ref("our Dialog.choice passes \"\" for no third button", "modules/fltk-core/src/main/scala/fltk/Dialog.scala"),
  )

  import DialogDriver.*

  private var shown: Seq[String] = Nil

  def run(): Unit =
    val win = Window(300, 100, "choice")
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    clickLater("No") { shown = visibleButtons.map(_.label) }
    val a = Dialog.choice("Save changes?", "Yes", "No") // default third button: ""
    assert(a == 1, s"choice returned $a")
    assert(shown.sorted == Seq("No", "Yes"), s"buttons shown: $shown")

    clickLater("Maybe") { shown = visibleButtons.map(_.label) }
    val b = Dialog.choice2("Really?", "Yes", "No", "Maybe")
    assert(b == Some(2), s"choice2 returned $b")
    assert(shown.size == 3, s"buttons shown: $shown")

    clickLater("Yes")(())
    val c = Dialog.choice2(10, 10, "Positioned", "Yes", "No", "")
    assert(c == Some(0), s"positioned choice2 returned $c")
