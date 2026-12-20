package learn.recipes

import fltk.*
import harness.Find

/** A tree of folders and files built from paths; picking an item shows its
  * path. Items are picked the way a click does in FLTK's default single
  * selection mode: `select_only` with the callback (Fl_Tree::handle in
  * src/Fl_Tree.cxx). The tree also calls back when an item is deselected,
  * opened or closed (`Fl_Tree::do_callback_for_item`), so the program must
  * only react to `TreeReason.Selected`.
  */
object FolderTree extends harness.Example:
  def source = harness.Source.recipe("recipes/FolderTree.scala", "I want a tree of folders, and to know which item was picked")
  def run(): Unit = _root_.recipes.FolderTree.main(Array.empty)

  override def selfTest(): Unit =
    val tree   = Find.all[Tree].head
    val status = Find.labelled[Frame]("Pick a file or a folder.")
    def pick(path: String): Unit =
      val item = tree.findItem(path).getOrElse(throw AssertionError(s"no item '$path'"))
      tree.selectOnly(item, doCallback = true)

    assert(!tree.showRoot && tree.isClose("Music") && tree.isOpen("Documents"), "open/closed at start")
    assert(tree.findItem("Music/Satie/Gymnopedie 1.mp3").isDefined && tree.findItem("notes.txt").isDefined,
      "the folders weren't made from the paths")

    pick("Documents/Letters/to the bank.txt")
    assert(status.label == "File Documents/Letters/to the bank.txt", status.label)
    pick("Documents") // deselects the file first: a callback with TreeReason.Deselected
    assert(status.label == "Folder Documents: 2 items", status.label)
    assert(tree.selectedItems.map(_.label) == Seq("Documents"), "more than one item selected")
    pick("Music/Bach") // inside a closed folder: picked from code all the same
    assert(status.label == "Folder Music/Bach: 1 item", status.label)

    // Opening and closing call back with Music as the item: the label must stay.
    tree.open("Music", doCallback = true)
    tree.close("Music")
    assert(status.label == "Folder Music/Bach: 1 item", s"changed by open/close: ${status.label}")

    pick("Documents/Letters") // for the screenshot
    assert(status.label == "Folder Documents/Letters: 2 items", status.label)
