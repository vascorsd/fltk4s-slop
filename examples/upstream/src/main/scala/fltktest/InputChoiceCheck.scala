package fltktest

import fltk.*
import harness.Find

/** Checks [[InputChoice]] from outside: the check button deactivates and
  * activates the group, and the terminal logs every callback.
  */
object InputChoiceCheck extends harness.Example:
  def source = harness.Source.fltk("test/input_choice.cxx")
  def run(): Unit = _root_.fltktest.InputChoice.main(Array.empty)

  override def selfTest(): Unit =
    val in          = Find.labelled[fltk.InputChoice]("Fl_Input_Choice:")
    val choice      = Find.labelled[Choice]("Fl_Choice:")
    val active      = Find.labelled[CheckButton]("Activate/deactivate")
    val tty         = Find.all[Terminal].head
    val activeGroup = in.parent.getOrElse(throw AssertionError("the input choice has no group"))
    assert(choice.parent.exists(_.raw == activeGroup.raw) && !activeGroup.isWindow, "not in one group")
    assert(in.value == "one" && choice.value == 1)
    in.doCallback()
    choice.doCallback()
    active.value = false
    active.doCallback()
    assert(!activeGroup.active && !in.activeR && !choice.activeR, "the group wasn't deactivated")
    // a click sets changed() before the callback; the callback clears it
    active.value = true
    active.setChanged()
    active.doCallback()
    assert(activeGroup.active && !active.changed)
    in.valueIndex = 2
    in.doCallback()
    val log = tty.text().linesIterator.map(_.trim).filter(_.nonEmpty).toList
    assert(log == List(
      "Fl_Input_Choice value='one'",
      "Fl_Choice       value='1'",
      "deactivate group",
      "activate group",
      "Callback: changed() is set",
      "Fl_Input_Choice value='three'"), log.mkString("\n"))
