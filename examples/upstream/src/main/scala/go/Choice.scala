// Ported from go-fltk `examples/choice/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/choice/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/upstream/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package go

import fltk.*

/** go-fltk examples/choice/main.go: a Choice whose items add, insert, remove
  * and relabel items of the same menu from their own callbacks.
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
    choice.add("Add item at end")(c => c.add("Added item")(_ => println("Added item selected")))
    choice.add("Insert item at start")(c => c.insert(0, "Inserted item")(_ => println("Inserted item selected")))
    choice.add("Remove first item")(c => c.remove(0))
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

  override def selfTest(): Unit =
    pick("An item")
    assert(printed.toList == List("Item selected"))
    pick("Add item at end")
    assert(labels.last == "Added item", labels)
    pick("Insert item at start")
    assert(labels.head == "Inserted item", labels)
    pick("Inserted item")
    assert(printed.last == "Inserted item selected")
    pick("Replace first label")
    assert(labels.head == "New label", labels)
    pick("Remove first item")
    assert(labels.head == "An item" && !labels.contains("New label"), labels)
    pick("Added item")
    assert(printed.last == "Added item selected")
