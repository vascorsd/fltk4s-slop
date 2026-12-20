package learn.recipes

import fltk.*
import harness.Find

/** A form where Enter presses OK (a [[ReturnButton]]) and Esc presses Cancel
  * (a button with Esc as its shortcut) instead of closing the window.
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
    val ok     = Find.labelled[ReturnButton]("OK")

    // Esc while typing: the input ignores the key, FLTK offers it as a
    // shortcut, Cancel takes it, and FLTK's fallback (closing the window,
    // Fl::handle_ in src/Fl.cxx) never runs.
    name.takeFocus()
    Find.typeText("Old")
    assert(name.value == "Old", s"typed '${name.value}'")
    assert(Find.key(Key.Escape), "Esc was not used")
    assert(status.label == "Cancelled." && name.value == "", s"after Esc: '${status.label}', '${name.value}'")
    assert(window.shown && window.visible, "Esc closed the window")

    // Enter while typing: an input calls back on Enter only if its `when`
    // says so (Fl_Input::handle_key in src/Fl_Input.cxx); this one doesn't,
    // so Enter goes on to the ReturnButton (Fl_Return_Button::handle).
    name.takeFocus() // pressing Cancel moved the focus to it
    Find.typeText("Draft 2")
    assert(Find.key(Key.Enter), "Enter was not used")
    assert(status.label == "Renamed to Draft 2.", status.label)
    assert(name.value == "Draft 2", name.value)

    // A deactivated OK no longer takes Enter (FLTK sends shortcuts only to
    // widgets that take events, Fl_Group::handle in src/Fl_Group.cxx).
    name.value = "Draft 3"
    ok.deactivate()
    Find.key(Key.Enter)
    assert(status.label == "Renamed to Draft 2.", s"an inactive OK was pressed: ${status.label}")
    ok.activate()
    name.takeFocus()
    assert(Find.key(Key.Enter) && status.label == "Renamed to Draft 3.", status.label)
