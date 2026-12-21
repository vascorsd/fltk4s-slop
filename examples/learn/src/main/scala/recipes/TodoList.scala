// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** A to-do list with check boxes: add items, tick them, remove the done
  * ones. The list is rebuilt from the program's own data whenever items
  * are removed: cfltk can check one item of a CheckBrowser but not uncheck
  * one, so the data, not the widget, is where the state lives.
  */
object TodoList:
  final case class Todo(text: String, done: Boolean)

  def main(args: Array[String]): Unit =
    val window = Window(320, 300, "To do")
    val entry  = Input(10, 10, 220, 28)
    val add    = ReturnButton(240, 10, 70, 28, "Add")
    val list   = CheckBrowser(10, 48, 300, 170)
    val status = Frame(10, 224, 300, 24)
    status.align = Align.Left | Align.Inside
    val removeDone = Button(10, 258, 140, 30, "Remove done")
    window.end()

    var todos = Vector(Todo("Buy bread", false), Todo("Water the plants", true), Todo("Call Ana", false))

    def showStatus(): Unit =
      status.label = s"${todos.count(_.done)} of ${todos.size} done"
      removeDone.active = todos.exists(_.done)
    def refill(): Unit = // the list, from the data
      list.clear()
      for t <- todos do list.add(t.text, t.done)
      showStatus()

    // A tick (or untick) by the user changes the widget; read it back.
    list.setCallback { l =>
      todos = todos.zipWithIndex.map((t, i) => t.copy(done = l.checked(i + 1)))
      showStatus()
    }
    add.setCallback { _ =>
      val text = entry.value.trim
      if text.nonEmpty then
        todos :+= Todo(text, false)
        list.add(text)
        entry.value = ""
        showStatus()
    }
    removeDone.setCallback { _ =>
      todos = todos.filterNot(_.done)
      refill()
    }

    refill()
    window.show()
    App.run()
