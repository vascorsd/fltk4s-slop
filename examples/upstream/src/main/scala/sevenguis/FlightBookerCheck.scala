package sevenguis

import fltk.*
import harness.Find

/** Checks [[FlightBooker]] from outside: invalid and reversed dates disable
  * Book, the inactive return field isn't left red, and Book shows the
  * booking in a message box.
  */
object FlightBookerCheck extends harness.Example:
  def source = harness.Source.goFltk("examples/7GUIs/flightbooker/main.go")
  def run(): Unit = _root_.sevenguis.FlightBooker.main(Array.empty)

  private var booked = ""

  override def selfTest(): Unit =
    val option                    = Find.all[Choice].head
    val List(startInput, returnIn) = Find.all[Input].filter(_.getClass == classOf[Input]): @unchecked
    val book                      = Find.labelled[Button]("Book")
    def pick(i: Int): Unit             = { option.value = i; option.doCallback() }
    def typeIn(in: Input, s: String)   = { in.value = s; in.doCallback() }

    assert(!returnIn.active && book.active, "one-way: return disabled, book enabled")
    typeIn(startInput, "31.02.2025")
    assert(!book.active && startInput.color == Color.Red, "invalid date accepted")
    typeIn(startInput, "01.03.2030")
    pick(_root_.sevenguis.FlightBooker.Return)
    assert(returnIn.active, "return input stays inactive")
    typeIn(returnIn, "28.02.2030")
    assert(!book.active, "return before start accepted")
    typeIn(returnIn, "not a date")
    assert(returnIn.color == Color.Red, "invalid return date accepted")
    // one-way again: the unused return field isn't left red
    pick(_root_.sevenguis.FlightBooker.OneWay)
    assert(!returnIn.active && returnIn.color == Color.Background2, "inactive return field left red")
    pick(_root_.sevenguis.FlightBooker.Return)
    typeIn(returnIn, "02.03.2030")
    assert(book.active && returnIn.color == Color.Background2, "valid return flight refused")
    // Book from a timer: the message box runs its own loop until the smoke
    // driver closes it at the deadline. Read its text while it's up.
    App.addTimeout(0.05)(_ => book.doCallback())
    App.addTimeout(0.3) { _ =>
      booked = Find.widgets.map(_.label).find(_.startsWith("You have booked")).getOrElse("")
    }

  override def finalCheck(): Unit =
    assert(booked == "You have booked a return flight on 01.03.2030 and 02.03.2030.", s"message '$booked'")
    assert(App.modal.isDefined, "message box not shown")
