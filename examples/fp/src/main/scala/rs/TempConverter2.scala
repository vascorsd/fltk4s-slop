// Ported from fltk-rs `fltk/examples/temp_converter2.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/temp_converter2.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/TempConverter2.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}

import fltk.{App, FloatInput, LabelType}
import fltk.effect.*
import harness.{Check, Logic}

/** fltk-rs examples/temp_converter2.rs: the converter with global styles.
  * The core version's channel-driven `waitEvent` loop is a merged stream of
  * the two inputs' messages here, each handled in order.
  */
object TempConverter2 extends harness.FpExample:
  def name    = "rs/temp_converter2"
  def mirrors = Some("examples/upstream/src/main/scala/rs/TempConverter2.scala")

  enum Message:
    case CelciusChanged, FahrenheitChanged

  private def cToF(v: Double) = v * 9.0 / 5.0 + 32.0
  private def fToC(v: Double) = (v - 32.0) * 5.0 / 9.0

  /** GUI thread. */
  private def makeLabel(label: String): fltk.Frame =
    val f = fltk.Frame().withLabel(label).withAlign(Align.Inside | Align.Bottom)
    f.labelType = LabelType.Engraved
    f

  private def initStyles(): Unit =
    App.setScheme(Scheme.Gleam)
    App.setBackgroundColor(170, 189, 206)
    App.setBackground2Color(255, 255, 255)
    App.setForegroundColor(0, 0, 0)
    App.setSelectionColor(255, 160, 63)
    App.setInactiveColor(130, 149, 166)
    App.setFontSize(16)

  final case class Ui(win: Window, inp1: Widget[FloatInput], inp2: Widget[FloatInput], failed: IO[Nothing])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _     <- Resource.eval(gui.exec { App.init(); initStyles() })
      built <- PortKit.built(gui) {
                 val win  = fltk.Window().withSize(150, 200)
                 val flex = fltk.Flex().withSize(130, 180).centerOf(win).column()
                 makeLabel("Celcius")
                 val inp1 = FloatInput().withSize(0, 40)
                 makeLabel("Fahrenheit")
                 val inp2 = FloatInput().withSize(0, 40)
                 flex.fixed(inp1, 30)
                 flex.fixed(inp2, 30)
                 flex.end()
                 win.end()
                 win.makeResizable(true)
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
      m1    <- inp1.subscribeCallbacks(_ => Message.CelciusChanged)
      m2    <- inp2.subscribeCallbacks(_ => Message.FahrenheitChanged)
      // as in the core loop, each message reads the input when it's handled
      failed <- Logic(m1.merge(m2).foreach {
                  case Message.CelciusChanged =>
                    gui.exec(inp2.core.value = f"${cToF(inp1.core.value.toDoubleOption.getOrElse(0.0))}%.4f")
                  case Message.FahrenheitChanged =>
                    gui.exec(inp1.core.value = f"${fToC(inp2.core.value.toDoubleOption.getOrElse(0.0))}%.4f")
                }.compile.drain)
    yield Ui(win, inp1, inp2, failed)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      _ <- inp2.exec { i => i.value = "212"; i.doCallback() }
      // the core version checks these at the deadline
      _ <- Check.eventually(inp1.exec(_.value).flatMap(v => Check(v == "100.0000", s"C = '$v'")))
      h <- gui.exec((inp1.core.h, inp2.core.h))
      _ <- Check(h == (30, 30), s"fixed heights ${h._1}, ${h._2}")
    yield ()
