package learn.recipes

import fltk.*
import harness.Find

/** Open Recent: inactive while empty; newest first, at most five; a name
  * with "/" or "&" shown as typed; picking one reopens it, after the menu's
  * callback, which moves it to the top.
  */
object OpenRecent extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/OpenRecent.scala",
    "I want an \"Open Recent\" submenu",
  )
  def run(): Unit = _root_.recipes.OpenRecent.main(Array.empty)

  override def minSmokeSeconds = 1.5
  import _root_.recipes.OpenRecent.Recent

  private def menu = Find.all[MenuBar].head
  /** The labels of the submenu's items. */
  private def recent: List[String] =
    val first = menu.findIndex(Recent) + 1
    (first until menu.size).iterator.map(menu.text).takeWhile(_.isDefined).flatten.toList
  private def open(name: String): Unit =
    Find.enter(Find.all[Input].head, name)
    Find.labelled[Widget]("Open").doCallback()

  override def selfTest(): Unit =
    assert(recent.isEmpty && !menu.findItem(Recent).get.active, s"at the start: $recent")
    for n <- List("one.txt", "two.txt", "notes.txt", "a/b.txt", "Tom & Jerry.txt", "six.txt") do open(n)
    assert(menu.findItem(Recent).get.active, "Open Recent inactive")
    assert(recent == List("1  six.txt", "2  Tom && Jerry.txt", "3  a/b.txt", "4  notes.txt", "5  two.txt"), s"recent: $recent")
    // Paths for finding are the labels joined with "/", without escapes
    // (Fl_Menu_::find_index); "&&" is in the label itself.
    Find.pickMenuItem(menu, s"$Recent/3  a/b.txt")
    assert(recent.head == "1  six.txt", "the menu changed inside its own callback")

  override def finalCheck(): Unit =
    assert(recent.take(2) == List("1  a/b.txt", "2  six.txt"), s"after picking a/b.txt: $recent")
    assert(Find.drawnTexts(Find.all[Frame].head) == List("Open: a/b.txt"), Find.all[Frame].head.label)
