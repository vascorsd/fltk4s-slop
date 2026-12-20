package fltktest

import fltk.*
import harness.Find

/** Checks [[Icon]] from outside: the menu offers no icon or a red, green or
  * blue one, and each can be picked. (The window's icon can't be read back:
  * neither FLTK nor cfltk has a getter for it.)
  */
object IconCheck extends harness.Example:
  def source = harness.Source.fltk("test/icon.cxx")
  def run(): Unit = _root_.fltktest.Icon.main(Array.empty)

  override def selfTest(): Unit =
    val choice = Find.labelled[Choice]("Window icon:")
    val labels = (0 until choice.size).flatMap(i => choice.at(i).flatMap(_.label))
    assert(labels == Seq("None", "Red", "Green", "Blue"), labels.toString)
    // each pick builds an icon image and sets it (or removes it): an error
    // there fails the check
    for label <- Seq("Red", "Blue", "None") do
      val item = Find.pickMenuItem(choice, label)
      assert(choice.choice.contains(label), s"picked $label, choice shows ${choice.choice}")
      assert(item.label.contains(label))
