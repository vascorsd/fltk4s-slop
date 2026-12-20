// Ported from go-fltk `examples/7GUIs/flightbooker/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/7GUIs/flightbooker/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/ports/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package sevenguis

import java.time.LocalDate
import java.time.format.{DateTimeFormatter, ResolverStyle}
import scala.util.Try

import fltk.*

/** 7GUIs task 3, Flight Booker (go-fltk examples/7GUIs/flightbooker, MIT):
  * a one-way or return flight, dates typed as dd.MM.yyyy. An invalid date
  * turns red, and Book is active only for a valid booking (a return flight
  * can't come back before it leaves). The Choice items have no callback of
  * their own, so picking one runs the Choice's callback.
  *
  * Deviation: switching back to a one-way flight clears the (now inactive)
  * return field's red; go-fltk leaves it red.
  */
object FlightBooker:
  val Height = 25; val Padding = 5; val Width = 200
  val OneWay = 0; val Return = 1
  private val fmt = DateTimeFormatter.ofPattern("dd.MM.uuuu").withResolverStyle(ResolverStyle.STRICT)

  def main(args: Array[String]): Unit =
    App.setScheme(Scheme.Gtk)
    val win = Window(Width + Padding * 2, Height * 4 + Padding * 2, "Book Flight")
    val col = Flex(Padding, Padding, Width, Height * 4).column()
    col.setPad(Padding)

    val optionChoice = Choice(0, 0, 0, 0)
    optionChoice.addChoice("one-way flight|return flight")
    optionChoice.value = OneWay
    val now        = LocalDate.now().format(fmt)
    val startInput = Input(0, 0, 0, 0)
    startInput.value = now
    val returnInput = Input(0, 0, 0, 0)
    returnInput.value = now
    val bookBtn = Button(0, 0, 0, 0, "Book")

    def validate(in: Input): Option[LocalDate] =
      val d = Try(LocalDate.parse(in.value, fmt)).toOption
      in.color = if d.isDefined then Color.Background2 else Color.Red
      in.redraw()
      d

    def update(): Unit =
      if optionChoice.value == OneWay then
        returnInput.deactivate()
        returnInput.color = Color.Background2 // not validated: not red
        returnInput.redraw()
        if validate(startInput).isDefined then bookBtn.activate() else bookBtn.deactivate()
      else
        returnInput.activate()
        (validate(startInput), validate(returnInput)) match
          case (Some(t1), Some(t2)) if !t1.isAfter(t2) => bookBtn.activate()
          case _                                      => bookBtn.deactivate()

    optionChoice.setCallback(_ => update())
    for in <- List(startInput, returnInput) do
      in.when = CallbackTrigger.Changed
      in.setCallback(_ => update())
    bookBtn.setCallback { _ =>
      Dialog.message(
        if optionChoice.value == OneWay then s"You have booked a one-way flight on ${startInput.value}."
        else s"You have booked a return flight on ${startInput.value} and ${returnInput.value}.")
    }
    update()
    col.end()
    win.end()
    win.show()
    App.run()
