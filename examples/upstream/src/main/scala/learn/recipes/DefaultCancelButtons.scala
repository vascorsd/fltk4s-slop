package learn.recipes

import fltk.*
import harness.Find

/** A form where Enter presses OK (a [[ReturnButton]]) and Esc presses Cancel
  * (a button with Esc as its shortcut) instead of closing the window. The
  * check sees the wiring (OK is a ReturnButton, Cancel's shortcut is Esc, the
  * input leaves Enter alone) and presses the buttons through their API:
  * cfltk can't set event data, so the keys themselves aren't sent.
  */
object DefaultCancelButtons extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/DefaultCancelButtons.scala",
    "I want Enter to press OK and Esc to press Cancel",
    harness.Ref("Fl::handle_: Esc closes the window only if no widget took it (FLTK 1.4)",
      "https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/src/Fl.cxx#L1567-L1571"),
    harness.Ref("TkDocs: dialog windows", "https://tkdocs.com/tutorial/windows.html"),
  )
  def run(): Unit = _root_.recipes.DefaultCancelButtons.main(Array.empty)

  override def selfTest(): Unit =
    val window = Find.window
    val name   = Find.all[Input].head
    val status = Find.labelled[Frame]("Type a name, then Enter or Esc.")
    val cancel = Find.labelled[Button]("Cancel")
    val ok     = Find.labelled[ReturnButton]("OK")

    // Esc: an input ignores the key, FLTK offers it as a shortcut and Cancel
    // takes it, so FLTK's fallback (closing the window, Fl::handle_ in
    // src/Fl.cxx) never runs.
    assert(cancel.shortcut == Shortcut.key(Key.Escape), s"Cancel's shortcut ${cancel.shortcut.code}")
    // Enter: an input calls back on Enter only if its `when` says so
    // (Fl_Input::handle_key in src/Fl_Input.cxx); this one doesn't, so Enter
    // goes on to the ReturnButton (Fl_Return_Button::handle).
    assert(!name.when.has(CallbackTrigger.EnterKey), s"the input takes Enter: when ${name.when.name}")
    // Not checked: the Esc and Enter keys themselves, nor that a deactivated
    // OK ignores Enter, as cfltk can't set event data (the key).

    name.value = "Old"
    Find.press(cancel)
    assert(status.label == "Cancelled." && name.value == "", s"after Cancel: '${status.label}', '${name.value}'")
    assert(window.shown && window.visible, "Cancel closed the window")

    name.value = "Draft 2"
    Find.press(ok)
    assert(status.label == "Renamed to Draft 2.", status.label)
    assert(name.value == "Draft 2", name.value)

    name.value = "Draft 3"
    Find.press(ok)
    assert(status.label == "Renamed to Draft 3.", status.label)
