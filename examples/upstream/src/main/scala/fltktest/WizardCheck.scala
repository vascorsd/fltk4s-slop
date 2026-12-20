package fltktest

import fltk.*
import harness.Find

/** Checks [[Wizard]] from outside: it starts on panel 1, shows one panel at
  * a time, and "Next Panel" / "Prev Panel" wrap around at either end.
  */
object WizardCheck extends harness.Example:
  def source = harness.Source.fltk("test/wizard.cxx")
  def run(): Unit = _root_.fltktest.Wizard.main(Array.empty)

  override def selfTest(): Unit =
    val wizard     = Find.all[fltk.Wizard].head
    val panels     = wizard.children
    val prevButton = Find.labelled[Button]("@< Prev Panel")
    val nextButton = Find.labelled[Button]("Next Panel @>")
    def current = wizard.value.map(_.label).getOrElse("none")
    def shown   = panels.filter(_.visible).map(_.label)
    assert(panels.map(_.label) == Seq("Panel 1", "Panel 2", "Panel 3"), s"panels ${panels.map(_.label)}")
    assert(current == "Panel 1" && shown == Seq("Panel 1"), s"start: $current, shown $shown")
    val forward = (1 to 4).map { _ => nextButton.doCallback(); current }
    assert(forward == Seq("Panel 2", "Panel 3", "Panel 1", "Panel 2"), s"next: $forward")
    val back = (1 to 3).map { _ => prevButton.doCallback(); current }
    assert(back == Seq("Panel 1", "Panel 3", "Panel 2"), s"prev: $back")
    assert(shown == Seq("Panel 2"), s"shown $shown")
    assert(panels(2).labelColor == Color.Blue && panels(2).labelSize == 20, "panel style")
