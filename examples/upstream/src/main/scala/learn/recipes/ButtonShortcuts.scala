package learn.recipes

import fltk.*
import harness.Find

/** Buttons with keyboard shortcuts: `&` in the label, or `shortcut` with a
  * modifier. The check presses the keys.
  */
object ButtonShortcuts extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/ButtonShortcuts.scala",
    "I want keyboard shortcuts on buttons (&Save, Ctrl-S)",
    harness.Ref("Fl_Widget::test_shortcut: the & in labels (FLTK 1.4)",
      "https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/src/fl_shortcut.cxx"),
    harness.Ref("TkDocs: the underline option", "https://tkdocs.com/tutorial/widgets.html"),
  )
  def run(): Unit = _root_.recipes.ButtonShortcuts.main(Array.empty)

  override def selfTest(): Unit =
    val shown = Find.all[Frame].head
    def press(c: Char, text: String, state: Shortcut = Shortcut.None): Boolean =
      Find.key(Key.fromChar(c), text, state)

    assert(shown.label == "1. Ada", shown.label)
    // The letter alone presses "&Next": no text field takes it first, and
    // FLTK tries the key as typed, then with its case swapped (Fl::handle_,
    // src/Fl.cxx), so 'n' matches the 'N' after the &.
    assert(press('n', "n"), "N was not used")
    assert(shown.label == "2. Grace", shown.label)
    // Alt (Option) with the letter. On macOS Option-P types "π"; FLTK then
    // compares the key itself (Fl_Widget::test_shortcut, src/fl_shortcut.cxx).
    assert(press('p', "π", Shortcut.Alt), "Alt-P was not used")
    assert(shown.label == "1. Ada", shown.label)
    press('p', "p")
    assert(shown.label == "5. Dennis", s"wrapping back: ${shown.label}")
    // A shortcut with a modifier needs the modifier (Fl::test_shortcut).
    assert(!press('r', "r"), "R alone was used")
    assert(shown.label == "5. Dennis", s"R alone pressed Reset: ${shown.label}")
    assert(press('r', "r", Shortcut.Command), "Cmd/Ctrl-R was not used")
    assert(shown.label == "1. Ada", shown.label)

    press('n', "n")
    assert(shown.label == "2. Grace", shown.label)
