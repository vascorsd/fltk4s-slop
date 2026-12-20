// Ported from go-fltk `examples/choice/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/choice/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/ports/licenses/go-fltk-MIT.txt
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
object Choice:
  def main(args: Array[String]): Unit =
    val win    = Window(300, 200, "")
    val choice = fltk.Choice(5, 5, 100, 20, "Choice")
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
