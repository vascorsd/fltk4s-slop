// Ported from fltk-rs `fltk/examples/temp_converter.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/temp_converter.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/TempConverter.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}

import fltk.FloatInput
import fltk.effect.*
import harness.{Check, Logic}

/** fltk-rs examples/temp_converter.rs: Celsius/Fahrenheit inputs that update
  * each other on every change: two streams, `inp1 edits -> convert -> inp2`
  * and the reverse. A value set from code doesn't run the other input's
  * callback, so there's no feedback loop.
  */
object TempConverter extends harness.FpExample:
  def name    = "rs/temp_converter"
  def mirrors = Some("examples/upstream/src/main/scala/rs/TempConverter.scala")

  def cToF(v: Double): Double = v * 9.0 / 5.0 + 32.0
  def fToC(v: Double): Double = (v - 32.0) * 5.0 / 9.0
  def parse(s: String): Double = if s.isEmpty then 0.0 else s.toDoubleOption.getOrElse(0.0)

  final case class Ui(win: Window, inp1: Widget[FloatInput], inp2: Widget[FloatInput], failed: IO[Nothing])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _     <- Resource.eval(gui.setScheme(Scheme.Gleam))
      built <- PortKit.built(gui) {
                 val win = fltk.Window().withSize(150, 200)
                 val col = fltk.Flex().column().withSize(130, 180).centerOf(win)
                 col.setPad(5)
                 fltk.Frame().withSize(0, 40).withLabel("Celcius").withAlign(Align.Inside | Align.Bottom)
                 val inp1 = FloatInput().withSize(0, 40)
                 fltk.Frame().withSize(0, 40).withLabel("Farenheit").withAlign(Align.Inside | Align.Bottom)
                 val inp2 = FloatInput().withSize(0, 40)
                 col.end()
                 win.end()
                 (win, (gui.wrap(inp1), gui.wrap(inp2)))
               }
      (win, (inp1, inp2)) = built
      _     <- Resource.eval(win.show)
      _     <- Resource.eval(gui.exec {
                 inp1.core.value = 0.0.toString
                 inp2.core.value = 32.0.toString
                 inp1.core.when = CallbackTrigger.Changed
                 inp2.core.when = CallbackTrigger.Changed
               })
      cs    <- inp1.subscribeCallbacks(_.value)
      fs    <- inp2.subscribeCallbacks(_.value)
      failed <- Logic(
                  cs.foreach(c => inp2.exec(_.value = f"${cToF(parse(c))}%.4f"))
                    .merge(fs.foreach(f => inp1.exec(_.value = f"${fToC(parse(f))}%.4f")))
                    .compile.drain
                )
    yield Ui(win, inp1, inp2, failed)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    def edit(i: Widget[FloatInput], v: String) = i.exec { x => x.value = v; x.doCallback() }
    def expect(i: Widget[FloatInput], v: String, what: String) =
      Check.eventually(i.exec(_.value).flatMap(x => Check(x == v, s"$what = '$x'")))
    for
      _ <- edit(inp1, "100") >> expect(inp2, "212.0000", "F")
      _ <- edit(inp2, "-40") >> expect(inp1, "-40.0000", "C")
      _ <- edit(inp1, "") >> expect(inp2, "32.0000", "F")
    yield ()
