// Ported from go-fltk `examples/choice/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/choice/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/upstream/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package go

import fltk.*

/** go-fltk examples/choice/main.go: a Choice whose items add, insert, remove
  * and relabel items of the same menu.
  *
  * Changed from the original: adding, inserting and removing run after the
  * item's callback (`App.execute`), not inside it. FLTK keeps using the picked
  * item after its callback returns, so changing the menu inside it can leave
  * FLTK reading freed memory (docs/FINDINGS.md 5.5); the core refuses it.
  * Relabeling doesn't move items and is fine inside.
  */
object Choice extends harness.Example:
  def source = harness.Source.goFltk("examples/choice/main.go")

  private var choice: fltk.Choice = null
  private val printed = collection.mutable.ArrayBuffer.empty[String]
  private def println(s: String): Unit = { printed += s; Console.println(s) }

  def run(): Unit =
    val win = Window(300, 200, "")
    choice = fltk.Choice(5, 5, 100, 20, "Choice")
    choice.add("An item")(_ => println("Item selected"))
    choice.add("Add item at end")(c => App.execute(() => c.add("Added item")(_ => println("Added item selected"))))
    choice.add("Insert item at start")(c =>
      App.execute(() => c.insert(0, "Inserted item")(_ => println("Inserted item selected"))))
    choice.add("Remove first item")(c => App.execute(() => c.remove(0)))
    // go-fltk's Replace(i, label): relabel item i
    choice.add("Replace first label")(c => c.at(0).foreach(_.label = "New label"))
    win.end()
    win.show()
    App.run()

  private def pick(label: String): Unit =
    val idx = choice.findIndex(label)
    assert(idx >= 0, s"no '$label' in ${labels}")
    choice.at(idx).get.doCallback(choice)

  private def labels = choice.items.flatMap(_.label).toList

  // Each step runs as a task queued after the previous one, so the menu
  // changes a step's pick queued have run before the next step checks.
  private var stepsDone = 0
  private def inOrder(steps: List[() => Unit]): Unit = steps match
    case step :: rest => App.execute { () => step(); stepsDone += 1; inOrder(rest) }
    case Nil          => ()

  override def selfTest(): Unit = inOrder(List(
    () => pick("An item"),
    () => { assert(printed.toList == List("Item selected")); pick("Add item at end") },
    () => { assert(labels.last == "Added item", labels); pick("Insert item at start") },
    () => { assert(labels.head == "Inserted item", labels); pick("Inserted item") },
    () => { assert(printed.last == "Inserted item selected"); pick("Replace first label") },
    () => { assert(labels.head == "New label", labels); pick("Remove first item") },
    () => { assert(labels.head == "An item" && !labels.contains("New label"), labels); pick("Added item") },
    () => assert(printed.last == "Added item selected"),
  ))

  override def finalCheck(): Unit = assert(stepsDone == 8, s"only $stepsDone of 8 steps ran")
