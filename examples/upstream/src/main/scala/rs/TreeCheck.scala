package rs

import fltk.*
import harness.Find

/** Checks [[Tree]] from outside: the first tree holds the current directory's
  * path under "/", and "Get Items" lists the second tree's selection.
  */
object TreeCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/tree.rs")
  def run(): Unit = _root_.rs.Tree.main(Array.empty)

  override def selfTest(): Unit =
    val List(tree, tree2) = Find.all[fltk.Tree]: @unchecked
    val but               = Find.labelled[Button]("Get Items")
    def report(): String =
      val out = java.io.ByteArrayOutputStream()
      Console.withOut(out)(Find.press(but))
      out.toString

    assert(tree.root.map(_.label).contains("/"), "root label")
    val currentDir = java.io.File(".").getAbsoluteFile.getParent.replace('\\', '/')
    val segments   = currentDir.split('/').count(_.nonEmpty)
    assert(tree.items.size == segments + 1, s"${tree.items.size} items for $segments path segments")
    assert(tree2.items.map(_.label) == Seq("ROOT", "First", "1st", "2nd", "3rd", "Second", "Third"),
      s"items ${tree2.items.map(_.label)}")
    val none = report()
    assert(none == "No items selected\n", none)
    assert(tree2.select("First/2nd/3rd") && tree2.select("Third"))
    val two = report()
    // FLTK's item_pathname starts at the root while the root is shown
    assert(two == "In total 2 items selected:\nROOT/First/2nd/3rd\nROOT/Third\n", two)

    // Not checked: the item focus following the mouse in the first tree (its
    // Move handler reads the mouse position): cfltk can't set event data.
    // The first tree lists the working directory, a path of this machine:
    // fold it under the first folder so the screenshot doesn't show it.
    val target = tree.items(1)
    target.close()
