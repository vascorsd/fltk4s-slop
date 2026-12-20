package learn.recipes

import fltk.*
import harness.Find

/** A list with columns to pick from: a click shows the line's details, a
  * double-click opens it in a window. The clicks are real mouse events, sent
  * through FLTK's dispatch to the browser. FLTK sets the click count only on
  * a mouse push (src/Fl_cocoa.mm, the mouse handler), so it is still set
  * when the arrow keys later move the selection; the program also checks
  * the event, and the arrow key below must not open anything.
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

    // The middle of line 2: lines are as high as the font (Fl_Browser::item_height
    // in src/Fl_Browser.cxx) and start below the 2-pixel border of the browser's
    // box (Fl_Browser_::bbox in src/Fl_Browser_.cxx).
    val lineH  = Draw.fontHeight(Font.Helvetica, list.textSize)
    val (x, y) = (list.x + 40, list.y + 2 + lineH + lineH / 2)
    Find.click(list, x, y)
    assert(list.value == 2, s"line ${list.value} selected by a click on line 2 (line height $lineH)")
    assert(details.label == "Alan Turing, Manchester. Phone 555-0102.", details.label)
    assert(App.windows.size == 1, "a single click opened a window")

    Find.click(list, x, y, clicks = 1) // the second click of a double-click
    val card = App.windows.find(_.label == "Alan Turing")
      .getOrElse(throw AssertionError(s"no window opened: ${App.windows.map(_.label)}"))
    assert(Find.all[Frame].exists(_.label == "Alan Turing\n555-0102\nManchester"), "the card's text")
    card.hide()

    // The arrow key moves the selection, with the click count still 1.
    assert(list.takeFocus(), "the list doesn't take the focus")
    assert(Find.key(Key.Down), "Down not used by the list")
    assert(list.value == 3 && details.label.startsWith("Grace Hopper,"), details.label)
    assert(App.windows.size == 1, "an arrow key after a double-click opened a window")
