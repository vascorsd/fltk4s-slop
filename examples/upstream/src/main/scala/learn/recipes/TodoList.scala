package learn.recipes

import fltk.*
import harness.Find

/** A to-do list: adding an item, ticking one (as a click does: the check
  * box flips, then the callback), and removing the done ones, which
  * rebuilds the list from the data.
  */
object TodoList extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/TodoList.scala",
    "I want a to-do list with check boxes",
  )
  def run(): Unit = _root_.recipes.TodoList.main(Array.empty)

  private def list   = Find.all[CheckBrowser].head
  private def status = Find.all[Frame].head.label
  private def items  = (1 to list.nitems).map(i => (list.text(i).getOrElse(""), list.checked(i))).toList

  override def selfTest(): Unit =
    val remove = Find.labelled[Button]("Remove done")
    assert(status == "1 of 3 done" && remove.active, s"$status, $items")
    Find.enter(Find.all[Input].head, "Feed the cat")
    Find.labelled[Widget]("Add").doCallback()
    assert(status == "1 of 4 done" && Find.all[Input].head.value == "", s"after Add: $status")
    list.setChecked(4) // what a click on the box does, then FLTK calls back
    list.doCallback()
    assert(status == "2 of 4 done", s"after a tick: $status")
    remove.doCallback()
    assert(items == List(("Buy bread", false), ("Call Ana", false)) && status == "0 of 2 done" && !remove.active,
      s"after Remove done: $items, $status, active ${remove.active}")
    Find.enter(Find.all[Input].head, "Book the train")
    Find.labelled[Widget]("Add").doCallback()
    list.setChecked(1)
    list.doCallback()
