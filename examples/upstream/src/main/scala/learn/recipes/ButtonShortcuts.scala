package learn.recipes

import fltk.*
import harness.Find

/** Buttons with keyboard shortcuts: `&` in the label, or `shortcut` with a
  * modifier. cfltk can't set event data (the keys), so the check sees the
  * shortcuts are set and presses the buttons through their API.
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
    val prev  = Find.labelled[Button]("&Previous")
    val next  = Find.labelled[Button]("&Next")
    val reset = Find.labelled[Button]("Reset")

    // The letter after the & is the shortcut (Fl_Widget::test_shortcut,
    // src/fl_shortcut.cxx), alone or with Alt; Reset's needs the modifier
    // (Fl::test_shortcut).
    assert(reset.shortcut == (Shortcut.Command | 'r'), s"Reset's shortcut ${reset.shortcut.code}")
    // Not checked: the keys pressing the buttons (N, Alt-P, Cmd-R) and R alone
    // not pressing Reset, as cfltk can't set event data (the keys).

    assert(shown.label == "1. Ada", shown.label)
    Find.press(next)
    assert(shown.label == "2. Grace", shown.label)
    Find.press(prev)
    assert(shown.label == "1. Ada", shown.label)
    Find.press(prev)
    assert(shown.label == "5. Dennis", s"wrapping back: ${shown.label}")
    Find.press(reset)
    assert(shown.label == "1. Ada", shown.label)

    Find.press(next)
    assert(shown.label == "2. Grace", shown.label)
