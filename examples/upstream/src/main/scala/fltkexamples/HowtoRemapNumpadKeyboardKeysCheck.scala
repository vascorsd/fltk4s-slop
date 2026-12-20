package fltkexamples

import fltk.*
import harness.Find

/** Checks [[HowtoRemapNumpadKeyboardKeys]] from outside: the input and the
  * check button, on. The remapping itself needs a keypad key with NumLock
  * off, and cfltk can't set the key of an event, so it isn't checked.
  */
object HowtoRemapNumpadKeyboardKeysCheck extends harness.Example:
  def source = harness.Source.fltk("examples/howto-remap-numpad-keyboard-keys.cxx")
  def run(): Unit = _root_.fltkexamples.HowtoRemapNumpadKeyboardKeys.main(Array.empty)

  override def selfTest(): Unit =
    val input = Find.labelled[Input]("Input:")
    val remap = Find.labelled[CheckButton]("Force numeric keypad to type numbers")
    assert(input.value.isEmpty && remap.value, s"input '${input.value}', remapping ${remap.value}")
