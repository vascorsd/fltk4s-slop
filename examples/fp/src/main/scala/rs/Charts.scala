// Ported from fltk-rs `fltk/examples/charts.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/charts.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/Charts.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}

import fltk.ChartType
import fltk.effect.*
import harness.Check

/** fltk-rs examples/charts.rs: a pie chart whose type a Choice switches;
  * the choice's values, as a stream, set the chart type.
  */
object Charts extends harness.FpExample:
  def name    = "rs/charts"
  def mirrors = Some("examples/upstream/src/main/scala/rs/Charts.scala")

  final case class Ui(win: Window, chart: Widget[fltk.Chart], choice: Widget[fltk.Choice], failed: IO[Nothing])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _      <- Resource.eval(gui.setScheme(Scheme.Gtk))
      win    <- gui.window(fltk.Window(100, 100, 800, 600, "Charts"))
      chart  <- win.child {
                  val c = fltk.Chart(0, 0, 800, 600) // sizeOfParent()
                  c.chartType = ChartType.Pie
                  c.setBounds(0.0, 100.0)
                  c.textSize = 18
                  c.add(88.4, "Rust", Color.fromHex(0xcc9c59))
                  c.add(8.4, "C++", Color.Red)
                  c.add(3.2, "C", Color.Black)
                  c.color = Color.White
                  c
                }
      choice <- win.child {
                  val c = fltk.Choice(300, 5, 200, 40, "Chart type")
                  c.addChoice("Bar | HorzBar | Line | Fill | Spike | Pie | SpecialPie")
                  c.value = 5
                  c.color = Color.White
                  c
                }
      _      <- Resource.eval(win.show)
      types  <- choice.subscribeCallbacks(c => ChartType(c.value))
      failed <- harness.Logic(types.foreach(t => chart.exec { c => c.chartType = t; c.redraw() }).compile.drain)
    yield Ui(win, chart, choice, failed)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      c <- chart.exec(c => (c.size, c.w, c.h, c.bounds))
      _ <- Check(c._1 == 3 && c._2 == 800 && c._3 == 600, s"chart $c")
      _ <- Check(c._4 == (0.0, 100.0), s"bounds ${c._4}")
      _ <- choice.exec { ch => ch.value = 2; ch.doCallback() }
      _ <- Check.eventually(chart.exec(_.chartType).flatMap(t => Check(t == ChartType.Line, s"type ${t.code}")))
    yield ()
