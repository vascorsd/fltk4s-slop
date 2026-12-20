package fltkhs

import fltk.*
import harness.Find

/** Checks [[TreeSimple]] from outside: escaped path names, the closed
  * branches, and what the callback prints when items are selected,
  * deselected, opened and closed.
  */
object TreeSimpleCheck extends harness.Example:
  def source = harness.Source.fltkhs("c-examples/tree-simple.c", harness.Source.fltk("examples/tree-simple.cxx"))
  def run(): Unit = Find.keepingOutput(_root_.fltkhs.TreeSimple.main(Array.empty))

  override def selfTest(): Unit =
    val tree = Find.all[Tree].head
    def last = Find.printed.lastOption.getOrElse("")
    val path = tree.findItem("Pathnames").get
    assert(path.children.map(_.label) == Seq("/bin", "/usr/sbin", "C:\\Program Files", "C:\\Documents and Settings"),
      path.children.map(_.label).toString)
    assert(tree.isClose("Simpsons") && tree.isOpen("Flintstones"))
    assert(tree.select("Flintstones/Wilma", doCallback = true))
    assert(last == "TreeCallback: Item selected='Wilma', Full pathname='Flintstones/Wilma'", last)
    assert(tree.open("Simpsons", doCallback = true) && last == "TreeCallback: Item 'Simpsons' opened", last)
    assert(tree.deselect("Flintstones/Wilma", doCallback = true) && last == "TreeCallback: Item 'Wilma' deselected", last)
    val usr = tree.findItem("Pathnames/\\/usr\\/sbin").get
    assert(tree.itemPathname(usr).contains("Pathnames/\\/usr\\/sbin"), tree.itemPathname(usr).toString)
    assert(tree.close("Simpsons") && last == "TreeCallback: Item 'Simpsons' closed", last)
