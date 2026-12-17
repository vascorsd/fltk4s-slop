// Ported from go-fltk `examples/7GUIs/temperature/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/7GUIs/temperature/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/upstream/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/sevenguis/Temperature.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package sevenguis

import cats.effect.{IO, Resource}
import fs2.Stream
import fs2.concurrent.SignallingRef

import fltk.effect.*
import harness.Check

/** 7GUIs task 2, Temperature Converter (go-fltk examples/7GUIs/temperature,
  * MIT), as two streams: each field's edits, converted, go into the other
  * field. Invalid input leaves the other field alone; setting a value from
  * code doesn't fire the other callback, so there's no update loop.
  */
object Temperature extends harness.FpExample:
  def name    = "sevenguis/temperature"
  def mirrors = Some("examples/upstream/src/main/scala/sevenguis/Temperature.scala")

  val Height = 25; val Padding = 5; val Width = 70

  type Field = Widget[fltk.FloatInput]

  /** Edits handled so far, and how many of them converted something. */
  final case class Stats(edits: Int, conversions: Int)

  final case class Ui(win: Window, cInput: Field, fInput: Field, stats: SignallingRef[IO, Stats], failed: IO[Nothing])

  def cToF(c: Double): Double = c * (9.0 / 5.0) + 32.0
  def fToC(f: Double): Double = (f - 32.0) * (5.0 / 9.0)

  private def field: fltk.FloatInput =
    val i = fltk.FloatInput(0, 0, 0, 0)
    i.when = CallbackTrigger.Changed
    i

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _      <- Resource.eval(gui.setScheme(Scheme.Gtk))
      win    <- gui.window(Width * 4 + Padding * 2, Height + Padding * 2, "TempConv")
      row    <- win.child { val r = fltk.Flex(Padding, Padding, Width * 4, Height).row(); r.setPad(Padding); r }
      cInput <- row.child(field)
      _      <- row.child(fltk.Frame(0, 0, 0, 0, "Celsius = "))
      fInput <- row.child(field)
      _      <- row.child(fltk.Frame(0, 0, 0, 0, "Fahrenheit"))
      _      <- Resource.eval(win.show)
      stats  <- Resource.eval(SignallingRef[IO].of(Stats(0, 0)))
      cEdits <- cInput.subscribeCallbacks(_.value)
      fEdits <- fInput.subscribeCallbacks(_.value)
      // `from`'s edits, converted, into `to`.
      convert = (edits: Stream[IO, String], fromUnit: String, toUnit: String, f: Double => Double, to: Field) =>
                  edits.evalMap { text =>
                    text.toDoubleOption match
                      case None => stats.update(s => s.copy(edits = s.edits + 1))
                      case Some(v) =>
                        val r = f(v)
                        IO.println(f"conv $v%f$fromUnit to $r%f$toUnit") >>
                          to.setValue(f"$r%.2f") >>
                          stats.update(s => Stats(s.edits + 1, s.conversions + 1))
                  }
      failed <- harness.Logic(
                  convert(cEdits, "C", "F", cToF, fInput)
                    .merge(convert(fEdits, "F", "C", fToC, cInput))
                    .compile.drain)
    yield Ui(win, cInput, fInput, stats, failed)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    // Types `s` into `in` (fires its callback) and waits until it's handled.
    def typeIn(in: Field, s: String): IO[Unit] =
      stats.get.flatMap { before =>
        in.exec { i => i.value = s; i.doCallback() } >> IO.race(stats.waitUntil(_.edits > before.edits), failed).void
      }
    for
      _ <- typeIn(cInput, "100")
      f <- fInput.value
      _ <- Check(f == "212.00", f)
      _ <- typeIn(fInput, "50")
      c <- cInput.value
      _ <- Check(c == "10.00", c)
      _ <- typeIn(cInput, "abc")
      f <- fInput.value
      _ <- Check(f == "50", s"invalid input changed F: $f")
      s <- stats.get
      _ <- Check(s.conversions == 2, s"${s.conversions} conversions (a loop?)")
    yield ()
