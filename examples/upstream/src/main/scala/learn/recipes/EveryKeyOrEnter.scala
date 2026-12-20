package learn.recipes

import fltk.*
import harness.Find

/** Three text fields with different `when`: every keystroke, only Enter,
  * and the default (leaving the field after a change).
  */
object EveryKeyOrEnter extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/EveryKeyOrEnter.scala",
    "I want to react on every keystroke, or only on Enter",
    harness.Ref("Fl_Input_::maybe_do_callback (FLTK 1.4)",
      "https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/src/Fl_Input_.cxx"),
    harness.Ref("7GUIs: Temperature Converter", "https://eugenkiss.github.io/7guis/tasks/"),
  )
  def run(): Unit = _root_.recipes.EveryKeyOrEnter.main(Array.empty)

  override def selfTest(): Unit =
    val List(everyKey, onEnter, default) = Find.all[Input]: @unchecked
    val List(everyKeySeen, onEnterSeen, defaultSeen) = Find.all[Frame]: @unchecked
    def typeInto(w: Widget, text: String): Unit =
      assert(w.takeFocus(), s"$w takes no focus")
      Find.typeText(text)

    // Changed: one call per key.
    typeInto(everyKey, "hello")
    assert(everyKeySeen.label == "5 calls: hello", everyKeySeen.label)

    // EnterKey: nothing while typing; Enter calls back, but only if the text
    // changed since the last call (Fl_Input::handle_key, src/Fl_Input.cxx;
    // do_callback clears the changed flag, src/Fl_Widget.cxx).
    typeInto(onEnter, "cats")
    assert(onEnterSeen.label == "no calls yet", onEnterSeen.label)
    assert(Find.key(Key.Enter), "Enter was not used")
    assert(onEnterSeen.label == "1 call: cats", onEnterSeen.label)
    Find.key(Key.Enter)
    assert(onEnterSeen.label == "1 call: cats", s"Enter without a change: ${onEnterSeen.label}")
    // Enter also selected the text (`insert_position(size(), 0)` there), so
    // typing replaces it.
    Find.typeText("dogs")
    assert(onEnter.value == "dogs", s"typed after Enter: '${onEnter.value}'")
    Find.key(Key.Enter)
    assert(onEnterSeen.label == "2 calls: dogs", onEnterSeen.label)
    // Leaving the Changed and EnterKey fields called nothing more.
    assert(everyKeySeen.label == "5 calls: hello", everyKeySeen.label)

    // Release (the default): nothing while typing; a call when the focus
    // leaves after a change (FL_UNFOCUS in Fl_Input_::handletext,
    // src/Fl_Input_.cxx), none when it leaves without one.
    typeInto(default, "birds")
    assert(defaultSeen.label == "no calls yet", defaultSeen.label)
    everyKey.takeFocus()
    assert(defaultSeen.label == "1 call: birds", defaultSeen.label)
    default.takeFocus()
    everyKey.takeFocus()
    assert(defaultSeen.label == "1 call: birds", s"left without a change: ${defaultSeen.label}")
    assert(onEnterSeen.label == "2 calls: dogs" && everyKeySeen.label == "5 calls: hello", "other fields called")
