package learn.recipes

import fltk.*
import harness.Find

/** A hand-made modal dialog that doesn't block: shown, answered, and its
  * answer handed to a function. Showing a modal window makes it FLTK's
  * `Fl::modal()` (`Fl_Cocoa_Window_Driver::makeWindow`, src/Fl_cocoa.mm);
  * hiding it hands that to the next modal window, if any
  * (`Fl_Window_Driver::hide_common`, src/Fl_Window_Driver.cxx). Esc and the
  * close button run the window's callback (`Fl::handle_`, src/Fl.cxx), which
  * the check calls directly.
  */
object CustomDialog extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/CustomDialog.scala",
    "I want my own dialog window with OK and Cancel",
    harness.Ref("Fl_Window::set_modal (FLTK 1.4)", "https://www.fltk.org/doc-1.4/classFl__Window.html"),
  )
  def run(): Unit = _root_.recipes.CustomDialog.main(Array.empty)

  override def selfTest(): Unit =
    val main   = Find.window
    val label  = Find.labelled[Frame]("Name: Ada")
    val rename = Find.labelled[Button]("Rename...")
    def dialog = App.windows.find(_.label == "Rename")

    /** Opens the dialog, types `text`, and closes it with `how`. */
    def answer(text: String)(how: WindowExt => Unit): Unit =
      rename.doCallback()
      val d = dialog.getOrElse(throw AssertionError("no dialog shown"))
      assert(App.windows.size == 2 && main.shown, s"${App.windows.size} windows")
      assert(App.modal.exists(_.label == "Rename"), "the dialog isn't modal")
      val input = Find.all[Input].head
      assert(input.value == label.label.stripPrefix("Name: "), s"input starts with '${input.value}'")
      input.value = text
      how(d)
      assert(App.windows.map(_.label) == List(main.label), s"windows shown: ${App.windows.map(_.label)}")
      assert(App.modal.isEmpty, "a modal window is left")
    def ok(d: WindowExt)     = Find.labelled[ReturnButton]("OK").doCallback()
    def cancel(d: WindowExt) = Find.labelled[Button]("Cancel").doCallback()
    def escape(d: WindowExt) = d.doCallback() // what Esc and the close button do

    answer("Grace Hopper")(ok)
    assert(label.label == "Name: Grace Hopper", label.label)
    answer("Nobody")(cancel)
    assert(label.label == "Name: Grace Hopper", s"Cancel changed it: ${label.label}")
    answer("Nobody")(escape)
    assert(label.label == "Name: Grace Hopper", s"Esc changed it: ${label.label}")
    answer("   ")(ok)
    assert(label.label == "Name: Grace Hopper", s"a blank name was taken: ${label.label}")
    answer("  Ada Lovelace ")(ok)
    assert(label.label == "Name: Ada Lovelace", label.label)
