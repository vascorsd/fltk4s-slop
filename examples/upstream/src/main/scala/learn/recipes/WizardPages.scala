package learn.recipes

import fltk.*
import harness.Find

/** Pages shown one at a time with Back and Next buttons (a Wizard). Back is
  * greyed out on the first page; on the last one Next becomes Finish (not
  * pressed here: it closes the window). `Fl_Wizard::prev` on the first page
  * and `next` on the last do nothing (src/Fl_Wizard.cxx).
  */
object WizardPages extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/WizardPages.scala",
    "I want pages with Back and Next buttons",
    harness.Ref("Fl_Wizard (FLTK 1.4)", "https://www.fltk.org/doc-1.4/classFl__Wizard.html"),
  )
  def run(): Unit = _root_.recipes.WizardPages.main(Array.empty)

  override def selfTest(): Unit =
    val wizard = Find.all[Wizard].head
    val pages  = wizard.children
    val back   = Find.labelled[Button]("Back")
    val next   = Find.labelled[ReturnButton]("Next")
    val step   = Find.labelled[Frame]("Step 1 of 3")
    val name   = Find.all[Input].head
    def at(i: Int, what: String): Unit =
      assert(wizard.index.contains(i), s"$what: page ${wizard.index}")
      assert(pages.indices.forall(p => pages(p).visible == (p == i)), s"$what: visible ${pages.map(_.visible)}")
      assert(step.label == s"Step ${i + 1} of 3", s"$what: ${step.label}")
      assert(back.active == (i > 0), s"$what: Back active ${back.active}")
      assert(next.label == (if i == 2 then "Finish" else "Next"), s"$what: ${next.label}")

    assert(pages.size == 3, s"${pages.size} pages")
    at(0, "at start")
    back.doCallback() // greyed out, but its callback can still run: prev() stays on page 0
    at(0, "Back on the first page")
    next.doCallback()
    at(1, "after Next")
    next.doCallback()
    at(2, "after Next, Next")
    def summary = Find.all[Frame].find(_.label.startsWith("All set")).map(_.label)
    assert(summary.contains("All set. Hello, stranger!"), s"summary $summary")
    back.doCallback()
    at(1, "Back from the last page")
    name.value = "  Ada  "
    next.doCallback()
    at(2, "Next with a name")
    assert(summary.contains("All set. Hello, Ada!"), s"summary $summary")
