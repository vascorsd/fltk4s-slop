package rs

import fltk.*
import harness.Find

/** Checks [[Tree]] from outside: the first tree holds the current directory's
  * path under "/", "Get Items" lists the second tree's selection, and a real
  * mouse move over an item of the first tree gives that item the focus.
  */
object TreeCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/tree.rs")
  def run(): Unit = _root_.rs.Tree.main(Array.empty)

  override def selfTest(): Unit =
    val List(tree, tree2) = Find.all[fltk.Tree]: @unchecked
    val but               = Find.labelled[Button]("Get Items")
    def report(): String =
      val out = java.io.ByteArrayOutputStream()
      Console.withOut(out)(but.doCallback())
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

    // The mouse moves into the tree (FLTK sends the tree FL_ENTER), then
    // within it, to the middle of the first child: that one gets the focus.
    val target = tree.items(1)
    assert(target.h > 0, "items laid out")
    val (mx, my) = (tree.x + tree.w / 2, target.y + target.h / 2)
    Find.mouse(Event.Move, tree, mx, my)
    Find.mouse(Event.Move, tree, mx, my)
    assert(tree.itemFocus.contains(target), s"focus ${tree.itemFocus.map(_.label)}, not ${target.label}")
    // The first tree lists the working directory, a path of this machine:
    // fold it under the first folder so the screenshot doesn't show it.
    target.close()
