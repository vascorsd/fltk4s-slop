// Ported from go-fltk `examples/7GUIs/flightbooker/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/7GUIs/flightbooker/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/upstream/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/sevenguis/FlightBooker.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package sevenguis

import cats.effect.{IO, Ref, Resource}
import java.time.LocalDate
import java.time.format.{DateTimeFormatter, ResolverStyle}
import scala.util.Try

import fltk.effect.*
import harness.{Check, Mvu}

/** 7GUIs task 3, Flight Booker (go-fltk examples/7GUIs/flightbooker, MIT).
  * The form is model / update / view: validation is a pure function of the
  * model, the view colours fields and (de)activates widgets. Booking reads the
  * form when the button is clicked and shows a (cancelable) message box.
  *
  * Deviation: switching back to a one-way flight clears the (now inactive)
  * return field's red; go-fltk leaves it red.
  */
object FlightBooker extends harness.FpExample:
  def name    = "sevenguis/flight_booker"
  def mirrors = Some("examples/upstream/src/main/scala/sevenguis/FlightBooker.scala")

  val Height = 25; val Padding = 5; val Width = 200
  private val fmt = DateTimeFormatter.ofPattern("dd.MM.uuuu").withResolverStyle(ResolverStyle.STRICT)
  val OneWay = 0
  val Return = 1

  // ---- model / update ------------------------------------------------------------
  final case class Model(option: Int, start: String, back: String):
    def startDate: Option[LocalDate] = parse(start)
    def backDate: Option[LocalDate]  = parse(back)
    def bookable: Boolean =
      if option == OneWay then startDate.isDefined
      else (startDate, backDate) match
        case (Some(t1), Some(t2)) => !t1.isAfter(t2)
        case _                    => false

  def parse(s: String): Option[LocalDate] = Try(LocalDate.parse(s, fmt)).toOption

  enum Msg:
    case OptionPicked(i: Int)
    case StartEdited(text: String)
    case ReturnEdited(text: String)

  def update(m: Model, msg: Msg): Model = msg match
    case Msg.OptionPicked(i)    => m.copy(option = i)
    case Msg.StartEdited(text)  => m.copy(start = text)
    case Msg.ReturnEdited(text) => m.copy(back = text)

  def bookingText(option: Int, start: String, back: String): String =
    if option == OneWay then s"You have booked a one-way flight on $start."
    else s"You have booked a return flight on $start and $back."

  // ---- view ------------------------------------------------------------------------
  final case class Ui(
      win: Window,
      optionChoice: Widget[fltk.Choice],
      startInput: Input,
      returnInput: Input,
      bookBtn: Button,
      mvu: Mvu[Model],
      booked: Ref[IO, String],
      failed: IO[Nothing]
  )

  // The core version's update(): the return field is only validated (and
  // coloured) for return flights; for one-way flights it isn't red.
  def view(start: Input, back: Input, book: Button)(m: Model): IO[Unit] =
    def colour(in: fltk.Input, ok: Boolean): Unit =
      in.color = if ok then Color.Background2 else Color.Red
      in.redraw()
    start.gui.exec {
      colour(start.core, m.startDate.isDefined)
      colour(back.core, m.option != Return || m.backDate.isDefined)
      back.core.active = m.option == Return
      book.core.active = m.bookable
    }

  private def input(value: String): fltk.Input =
    val i = fltk.Input(0, 0, 0, 0)
    i.value = value
    i.when = CallbackTrigger.Changed
    i

  def ui(gui: Gui): Resource[IO, Ui] =
    val now = LocalDate.now().format(fmt)
    for
      _       <- Resource.eval(gui.setScheme(Scheme.Gtk))
      win     <- gui.window(Width + Padding * 2, Height * 4 + Padding * 2, "Book Flight")
      col     <- win.child { val c = fltk.Flex(Padding, Padding, Width, Height * 4).column(); c.setPad(Padding); c }
      choice  <- col.child { val c = fltk.Choice(0, 0, 0, 0); c.addChoice("one-way flight|return flight"); c.value = OneWay; c }
      start   <- col.child(input(now))
      back    <- col.child(input(now))
      book    <- col.child(fltk.Button(0, 0, 0, 0, "Book"))
      _       <- Resource.eval(win.show)
      picks   <- choice.subscribeCallbacks(c => Msg.OptionPicked(c.value))
      starts  <- start.subscribeCallbacks(i => Msg.StartEdited(i.value))
      backs   <- back.subscribeCallbacks(i => Msg.ReturnEdited(i.value))
      mvu     <- Mvu(Model(OneWay, now, now), picks.merge(starts).merge(backs))(update)((_, m) => view(start, back, book)(m))
      // Like the core version, booking reads the form when the button is clicked.
      clicks  <- book.subscribeCallbacks(_ => bookingText(choice.core.value, start.core.value, back.core.value))
      booked  <- Resource.eval(Ref[IO].of(""))
      failed  <- harness.Logic(clicks.foreach(text => booked.set(text) >> gui.message(text)).compile.drain)
    yield Ui(win, choice, start, back, book, mvu, booked, IO.race(failed, mvu.failed).flatMap(_.merge))

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    def pick(i: Int)                 = mvu.after(optionChoice.exec { c => c.value = i; c.doCallback() })
    def typeIn(in: Input, s: String) = mvu.after(in.exec { i => i.value = s; i.doCallback() })
    def state = gui.exec((returnInput.core.active, bookBtn.core.active, startInput.core.color, returnInput.core.color))
    for
      s <- state
      _ <- Check(!s._1 && s._2, "one-way: return disabled, book enabled")
      _ <- typeIn(startInput, "31.02.2025")
      s <- state
      _ <- Check(!s._2 && s._3 == Color.Red, "invalid date accepted")
      _ <- typeIn(startInput, "01.03.2030")
      _ <- pick(Return)
      s <- state
      _ <- Check(s._1, "return input stays inactive")
      _ <- typeIn(returnInput, "28.02.2030")
      s <- state
      _ <- Check(!s._2, "return before start accepted")
      _ <- typeIn(returnInput, "not a date")
      s <- state
      _ <- Check(s._4 == Color.Red, "invalid return date accepted")
      // one-way again: the unused return field isn't left red
      _ <- pick(OneWay)
      s <- state
      _ <- Check(!s._1 && s._4 == Color.Background2, "inactive return field left red")
      _ <- pick(Return)
      _ <- typeIn(returnInput, "02.03.2030")
      s <- state
      _ <- Check(s._2 && s._4 == Color.Background2, "valid return flight refused")
      // Book: the message box stays up (its fiber waits) until the UI is
      // released, which cancels the fiber and so closes the box.
      _ <- bookBtn.click
      _ <- Check.eventually(for
             b     <- booked.get
             modal <- gui.exec(fltk.App.modal.isDefined)
             _     <- Check(b == "You have booked a return flight on 01.03.2030 and 02.03.2030.", b)
             _     <- Check(modal, "message box not shown")
           yield ())
    yield ()
