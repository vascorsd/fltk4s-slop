// Ported from go-fltk `examples/7GUIs/flightbooker/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/7GUIs/flightbooker/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/upstream/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package sevenguis

import fltk.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import scala.util.Try

/** 7GUIs task 3, Flight Booker (go-fltk examples/7GUIs/flightbooker, MIT).
  * The Choice items have no callback of their own, so picking one runs the
  * Choice's callback.
  *
  * Deviation: switching back to a one-way flight clears the (now inactive)
  * return field's red; go-fltk leaves it red.
  */
object FlightBooker extends harness.Example:
  def source = harness.Source.goFltk("examples/7GUIs/flightbooker/main.go")

  val Height = 25; val Padding = 5; val Width = 200
  private val fmt = DateTimeFormatter.ofPattern("dd.MM.uuuu").withResolverStyle(java.time.format.ResolverStyle.STRICT)
  private val OneWay = 0
  private val Return = 1

  private var optionChoice: Choice = null
  private var startInput: Input    = null
  private var returnInput: Input   = null
  private var bookBtn: Button      = null
  private var option               = OneWay
  @volatile private var booked     = ""

  private def validate(in: Input): Option[LocalDate] =
    val d = Try(LocalDate.parse(in.value, fmt)).toOption
    in.color = if d.isDefined then Color.Background2 else Color.Red
    in.redraw()
    d

  private def update(): Unit =
    option = optionChoice.value
    if option == OneWay then
      returnInput.deactivate()
      returnInput.color = Color.Background2 // not validated: not red
      returnInput.redraw()
      if validate(startInput).isDefined then bookBtn.activate() else bookBtn.deactivate()
    else
      returnInput.activate()
      (validate(startInput), validate(returnInput)) match
        case (Some(t1), Some(t2)) if !t1.isAfter(t2) => bookBtn.activate()
        case _                                      => bookBtn.deactivate()

  def run(): Unit =
    App.setScheme(Scheme.Gtk)
    val win = Window(Width + Padding * 2, Height * 4 + Padding * 2, "Book Flight")
    val col = Flex(Padding, Padding, Width, Height * 4).column()
    col.setPad(Padding)

    optionChoice = Choice(0, 0, 0, 0)
    optionChoice.addChoice("one-way flight|return flight")
    optionChoice.value = OneWay
    optionChoice.setCallback(_ => update())

    val now = LocalDate.now().format(fmt)
    startInput = Input(0, 0, 0, 0)
    startInput.value = now
    startInput.when = CallbackTrigger.Changed
    startInput.setCallback(_ => update())

    returnInput = Input(0, 0, 0, 0)
    returnInput.value = now
    returnInput.when = CallbackTrigger.Changed
    returnInput.setCallback(_ => update())

    bookBtn = Button(0, 0, 0, 0)
    bookBtn.label = "Book"
    bookBtn.setCallback { _ =>
      booked =
        if option == OneWay then s"You have booked a one-way flight on ${startInput.value}."
        else s"You have booked a return flight on ${startInput.value} and ${returnInput.value}."
      Dialog.message(booked)
    }
    update()
    col.end()
    win.end()
    win.show()
    App.run()

  private def pick(i: Int): Unit = { optionChoice.value = i; optionChoice.doCallback() }
  private def typeIn(in: Input, s: String): Unit = { in.value = s; in.doCallback() }

  override def selfTest(): Unit =
    assert(!returnInput.active && bookBtn.active, "one-way: return disabled, book enabled")
    typeIn(startInput, "31.02.2025")
    assert(!bookBtn.active && startInput.color == Color.Red, "invalid date accepted")
    typeIn(startInput, "01.03.2030")
    pick(Return)
    assert(returnInput.active, "return input stays inactive")
    typeIn(returnInput, "28.02.2030")
    assert(!bookBtn.active, "return before start accepted")
    typeIn(returnInput, "not a date")
    assert(returnInput.color == Color.Red, "invalid return date accepted")
    // one-way again: the unused return field isn't left red
    pick(OneWay)
    assert(!returnInput.active && returnInput.color == Color.Background2, "inactive return field left red")
    pick(Return)
    typeIn(returnInput, "02.03.2030")
    assert(bookBtn.active && returnInput.color == Color.Background2, "valid return flight refused")
    // Book from a timer: the message box runs its own loop until the smoke
    // driver closes it at the deadline (checked in finalCheck).
    App.addTimeout(0.05)(_ => bookBtn.doCallback())

  override def finalCheck(): Unit =
    assert(booked == "You have booked a return flight on 01.03.2030 and 02.03.2030.", booked)
    assert(App.modal.isDefined, "message box not shown")
