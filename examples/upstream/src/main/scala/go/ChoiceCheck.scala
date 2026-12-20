package go

import fltk.*
import harness.Find

/** Checks [[Choice]] from outside: each item's callback prints, and the items
  * add, insert, relabel and remove items of the menu.
  */
object ChoiceCheck extends harness.Example:
  def source = harness.Source.goFltk("examples/choice/main.go")
  def run(): Unit = Find.keepingOutput(_root_.go.Choice.main(Array.empty))

  private def choice = Find.all[fltk.Choice].head

  /** What a pick does here: the item's callback, without changing the
    * menu's value (the Choice keeps showing what it showed).
    */
  private def pick(label: String): Unit =
    val idx = choice.findIndex(label)
    assert(idx >= 0, s"no '$label' in ${labels}")
    choice.at(idx).get.doCallback(choice)

  private def labels  = choice.items.flatMap(_.label).toList
  private def printed = Find.printed

  // Each step runs as a task queued after the previous one, so the menu
  // changes a step's pick queued have run before the next step checks.
  private var stepsDone = 0
  private def inOrder(steps: List[() => Unit]): Unit = steps match
    case step :: rest => App.execute { () => step(); stepsDone += 1; inOrder(rest) }
    case Nil          => ()

  override def selfTest(): Unit = inOrder(List(
    () => pick("An item"),
    () => { assert(printed == List("Item selected"), printed); pick("Add item at end") },
    () => { assert(labels.last == "Added item", labels); pick("Insert item at start") },
    () => { assert(labels.head == "Inserted item", labels); pick("Inserted item") },
    () => { assert(printed.last == "Inserted item selected", printed); pick("Replace first label") },
    () => { assert(labels.head == "New label", labels); pick("Remove first item") },
    () => { assert(labels.head == "An item" && !labels.contains("New label"), labels); pick("Added item") },
    () => assert(printed.last == "Added item selected", printed),
  ))

  override def finalCheck(): Unit = assert(stepsDone == 8, s"only $stepsDone of 8 steps ran")
