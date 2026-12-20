package fltkexamples

import fltk.*
import harness.Find

/** Checks [[HowtoRemapNumpadKeyboardKeys]] from outside: it presses keypad 7
  * as it comes with NumLock off (keysym Home, original key KP 7, no text),
  * through `Fl::handle` and so the program's dispatcher. With the remapping
  * on, the input gets a '7'; off, it is Home: nothing typed, the cursor at 0.
  */
object HowtoRemapNumpadKeyboardKeysCheck extends harness.Example:
  def source = harness.Source.fltk("examples/howto-remap-numpad-keyboard-keys.cxx")
  def run(): Unit = _root_.fltkexamples.HowtoRemapNumpadKeyboardKeys.main(Array.empty)

  override def selfTest(): Unit =
    val input = Find.labelled[Input]("Input:")
    val remap = Find.labelled[CheckButton]("Force numeric keypad to type numbers")
    def keypad7(): Unit = { val _ = Find.key(Key.Home, original = Some(Key(Key.KP.code + '7'))) }
    input.takeFocus()
    input.value = "12"
    input.position = 2
    keypad7()
    assert(input.value == "127", s"remapping on: '${input.value}'")
    remap.value = false
    keypad7() // Home: moves the cursor, types nothing
    assert(input.value == "127" && input.position == 0, s"remapping off: '${input.value}' at ${input.position}")
