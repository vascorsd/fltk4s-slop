package regress

import fltk.*

/** Tree items are raw `Fl_Tree_Item*` owned by the tree: `remove`, `clear`,
  * `clear_children`, `remove_child` and `replace` free them (and their
  * children) behind any handle (go-fltk's tree.go, fltk-rs's weak
  * `was_deleted`, which reads the freed parent). Our handles must report
  * `isDeleted` and throw instead of using freed memory, even when a new item
  * reuses the freed address.
  */
object TreeItemAfterRemove extends harness.Example:
  def source = harness.Source.regression(
    "tree item handle after the item was removed",
    harness.Ref("go-fltk TreeItem is a raw pointer; Remove/Clear free it", harness.Project.GoFltk.url("tree.go#L28-L46")),
    harness.Ref("fltk-rs TreeItem::was_deleted reads the parent", harness.Project.FltkRs.url("fltk/src/tree.rs#L1699-L1712")),
    harness.Ref("our TreeItem liveness", "modules/fltk-core/src/main/scala/fltk/Tree.scala"),
  )

  private var tree: Tree = null

  def run(): Unit =
    val win = Window(100, 100, 300, 300, "tree items")
    tree = Tree(10, 10, 280, 280)
    win.end()
    win.show()
    App.run()

  private def gone(i: TreeItem, what: String): Unit =
    assert(i.isDeleted, s"$what: not deleted")
    val threw = try { i.label; false } catch case _: TreeItemDeletedException => true
    assert(threw, s"$what: label didn't throw")
    val threw2 = try { tree.remove(i); false } catch case _: TreeItemDeletedException => true
    assert(threw2, s"$what: tree.remove didn't throw")

  override def selfTest(): Unit =
    val a  = tree.add("A").get
    val a1 = tree.add("A/1").get
    val a2 = tree.add("A/1/2").get
    val b  = tree.add("B").get
    a1.userData = "payload"
    assert(tree.findItem("A/1").contains(a1) && a1.userDataAs[String].contains("payload"))

    // remove: the item and its subtree die, siblings live
    assert(tree.remove(a1))
    gone(a1, "removed item"); gone(a2, "child of removed item")
    assert(!a.isDeleted && a.childCount == 0 && b.label == "B")
    // New items may reuse the freed addresses: the old handles stay dead.
    val fresh = (1 to 50).map(i => tree.add(s"A/n$i").get)
    gone(a1, "after reuse"); gone(a2, "after reuse")
    assert(fresh.forall(!_.isDeleted) && fresh.head.userData.isEmpty, "new items are fine, without the old data")

    // clearChildren / removeChild
    tree.clearChildren(a)
    fresh.foreach(gone(_, "cleared child"))
    val c = tree.add("A/c").get
    assert(a.removeChild("c") && !a.removeChild("c"))
    gone(c, "removeChild")

    // replace: a new detached item takes b's place
    val bb = tree.add("B/x").get
    assert(b.replace(TreeItem(tree, "B3")).isDefined)
    gone(b, "replaced item"); gone(bb, "child of replaced item")
    assert(tree.findItem("B3").isDefined)

    // callbackItem: FLTK keeps pointing at a removed or cleared item (its
    // clear() and remove() don't reset it); ours must not hand it out
    val d = tree.add("D").get
    tree.callbackItem = d
    assert(tree.callbackItem.contains(d))
    assert(tree.remove(d))
    assert(tree.callbackItem.isEmpty, "callbackItem after remove")
    tree.callbackItem = a // a survivor stays
    tree.clearChildren(tree.findItem("B3").get)
    assert(tree.callbackItem.contains(a), "callbackItem of a survivor")

    // clear: everything, the root too
    val root = tree.root.get
    tree.callbackItem = tree.add("A/cb").get
    tree.clear()
    assert(tree.callbackItem.isEmpty, "callbackItem after clear")
    gone(root, "root after clear"); gone(a, "item after clear")
    assert(tree.root.isEmpty && tree.items.isEmpty)
    val again = tree.add("again").get
    assert(!again.isDeleted && again.label == "again")

    // deleting the tree widget kills every handle
    val t2 = Tree(0, 0, 10, 10)
    val i2 = t2.add("x").get
    t2.delete()
    assert(i2.isDeleted, "item of a deleted tree")
