package rs

import fltk.*
import harness.Find

/** Checks [[Wizard]] from outside: "Show wizard" opens a three-page wizard
  * whose next/previous buttons move between the pages, and prev on the
  * first page stays there.
  */
object WizardCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/wizard.rs")
  def run(): Unit = _root_.rs.Wizard.main(Array.empty)

  override def selfTest(): Unit =
    Find.labelled[Button]("Show wizard").doCallback()
    val wizard = Find.all[fltk.Wizard].head
    val pages  = wizard.children.toList
    // the pages' buttons, in creation order: next | previous, next | previous
    val List(b1, b2, b3, b4) = Find.all[Button].filter(b => b.label == "next" || b.label == "previous"): @unchecked
    assert(List(b1, b2, b3, b4).map(_.label) == List("next", "previous", "next", "previous"))
    def page = wizard.index
    assert(pages.size == 3, s"${pages.size} pages")
    assert(page == Some(0), s"page $page")
    b1.doCallback(); assert(page == Some(1) && pages(1).visible && !pages(0).visible, s"page $page")
    b3.doCallback(); assert(page == Some(2), s"page $page")
    b4.doCallback(); b2.doCallback(); assert(page == Some(0), s"page $page")
    wizard.prev(); assert(page == Some(0), "prev on the first page stays")
    wizard.setIndex(2); assert(wizard.currentWidget.contains(pages(2)))
