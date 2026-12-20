package fltkexamples

import fltk.*
import harness.Find

/** Checks [[TreeCustomSort]] from outside: about 200 random numbers, which
  * "Fwd" sorts up and "Rev" down, moving the items themselves.
  */
object TreeCustomSortCheck extends harness.Example:
  def source = harness.Source.fltk("examples/tree-custom-sort.cxx")
  def run(): Unit = _root_.fltkexamples.TreeCustomSort.main(Array.empty)

  override def selfTest(): Unit =
    val tree = Find.all[Tree].head
    val fwd  = Find.labelled[Button]("Fwd")
    val rev  = Find.labelled[Button]("Rev")
    def numbers = tree.root.get.children.map(_.label.toLong)
    val before = numbers
    // add() doesn't duplicate an existing label, so a repeated number makes it fewer than 200
    assert(before.size > 190 && before.forall(n => n >= 0 && n <= 1000000), s"${before.size} items")
    fwd.doCallback()
    assert(numbers == before.sorted, s"Fwd: ${numbers.take(5)}...")
    rev.doCallback()
    assert(numbers == before.sorted.reverse, s"Rev: ${numbers.take(5)}...")
    // the item objects move (labels are unique): the last one goes to the top
    val root = tree.root.get
    val last = root.child(root.childCount - 1).get
    fwd.doCallback()
    assert(root.child(0).get.label == last.label, "Fwd didn't move the smallest item to the top")
