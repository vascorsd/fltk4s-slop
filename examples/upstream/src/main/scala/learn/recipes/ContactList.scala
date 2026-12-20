package learn.recipes

import fltk.*
import harness.Find

/** A list with columns to pick from: picking a line shows its details. The
  * check selects lines through the browser's API and runs its callback,
  * outside a mouse release: the program checks the event, so that (like an
  * arrow key moving the selection) opens no window. A double-click opening
  * the line needs the click count, which cfltk can't set, so it isn't checked.
  */
object ContactList extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/ContactList.scala",
    "I want a list with columns: a click shows the details, a double-click opens the line",
    harness.Ref("Erco's FLTK cheat page: Fl_Browser with columns", "https://www.seriss.com/people/erco/fltk/"),
  )
  def run(): Unit = _root_.recipes.ContactList.main(Array.empty)

  override def selfTest(): Unit =
    val list    = Find.all[HoldBrowser].head
    val details = Find.labelled[Frame]("Click a contact, double-click to open it.")
    assert(list.size == 5 && list.text(2).contains("Alan Turing\t555-0102\tManchester"), list.text(2).toString)
    assert(list.columnWidths == Seq(150, 110), list.columnWidths.toString)

    assert(list.select(2) && list.value == 2, s"line ${list.value} selected")
    list.doCallback()
    assert(details.label == "Alan Turing, Manchester. Phone 555-0102.", details.label)
    assert(App.windows.size == 1, "a selection outside a mouse release opened a window")
    // Not checked: a click selecting the line, and a double-click opening it in
    // a window, as cfltk can't set event data (the mouse position, the clicks).

    assert(list.select(3) && list.value == 3, s"line ${list.value} selected")
    list.doCallback()
    assert(details.label.startsWith("Grace Hopper,"), details.label)
    assert(App.windows.size == 1, s"windows ${App.windows.map(_.label)}")
