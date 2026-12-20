package learn.recipes

import fltk.*
import harness.Find

/** Three text fields with different `when`: every keystroke, only Enter,
  * and the default (leaving the field after a change). cfltk can't set event
  * data, so the check doesn't type: it sets each field's `when`-dependent
  * calls up through the API (a callback per key, one for Enter) and moves the
  * focus, whose Unfocus event carries no data.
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
    assert(everyKey.when == CallbackTrigger.Changed && onEnter.when == CallbackTrigger.EnterKey &&
      default.when == CallbackTrigger.Release, s"when: ${List(everyKey, onEnter, default).map(_.when.name)}")

    // Changed: one call per key, as typing "hello" makes.
    for n <- 1 to 5 do Find.enter(everyKey, "hello".take(n))
    assert(everyKeySeen.label == "5 calls: hello", everyKeySeen.label)

    // EnterKey: one call per Enter.
    assert(onEnterSeen.label == "no calls yet", onEnterSeen.label)
    Find.enter(onEnter, "cats")
    assert(onEnterSeen.label == "1 call: cats", onEnterSeen.label)
    Find.enter(onEnter, "dogs")
    assert(onEnterSeen.label == "2 calls: dogs", onEnterSeen.label)
    // Not checked: no call while typing, none for Enter without a change, and
    // Enter selecting the text, as cfltk can't set event data (the keys).
    assert(everyKeySeen.label == "5 calls: hello", everyKeySeen.label)

    // Release (the default): a call when the focus leaves after a change
    // (FL_UNFOCUS in Fl_Input_::handletext, src/Fl_Input_.cxx), none when it
    // leaves without one. Setting a value clears the changed flag
    // (Fl_Input_::static_value), so the check sets it as typing does.
    assert(default.takeFocus(), s"$default takes no focus")
    default.value = "birds"
    default.setChanged()
    assert(defaultSeen.label == "no calls yet", defaultSeen.label)
    assert(everyKey.takeFocus(), s"$everyKey takes no focus")
    assert(defaultSeen.label == "1 call: birds", defaultSeen.label)
    default.takeFocus()
    everyKey.takeFocus()
    assert(defaultSeen.label == "1 call: birds", s"left without a change: ${defaultSeen.label}")
    assert(onEnterSeen.label == "2 calls: dogs" && everyKeySeen.label == "5 calls: hello", "other fields called")
