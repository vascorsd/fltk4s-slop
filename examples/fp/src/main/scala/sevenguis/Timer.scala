// Ported from go-fltk `examples/7GUIs/timer/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/7GUIs/timer/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/upstream/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/sevenguis/Timer.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package sevenguis

import cats.effect.{IO, Resource}
import fs2.Stream
import scala.concurrent.duration.*

import fltk.effect.*
import harness.{Check, Mvu}

/** 7GUIs task 4, Timer (go-fltk examples/7GUIs/timer, MIT): a 100 ms tick
  * stream (cats-effect's timer, no thread of our own) drives a model that the
  * view puts on a progress bar; a slider sets the duration.
  *
  * Deviation: the elapsed time adds up the time between ticks and stops at
  * the duration, so raising the duration resumes it from there, as 7GUIs
  * asks. go-fltk shows the time since Reset, which jumps ahead then.
  */
object Timer extends harness.FpExample:
  def name    = "sevenguis/timer"
  def mirrors = Some("examples/upstream/src/main/scala/sevenguis/Timer.scala")

  val Height = 25; val Padding = 10; val Width = 180; val LabelWidth = 110
  val DurationDefault = 15.0; val DurationMaximum = 30.0

  // ---- model / update ------------------------------------------------------------
  /** `lastTick` is a `System.nanoTime` value; `ticks` counts the ticks that
    * moved the bar.
    */
  final case class Model(lastTick: Long, duration: Double, elapsed: Double, ticks: Int)

  enum Msg:
    case Tick(now: Long)
    case DurationSet(seconds: Double)
    case Reset

  def update(m: Model, msg: Msg): Model = msg match
    case Msg.Tick(now) =>
      // the elapsed time grows up to the duration and stays there
      val ticked = m.copy(lastTick = now)
      if m.elapsed < m.duration then
        ticked.copy(elapsed = math.min(m.duration, m.elapsed + (now - m.lastTick) / 1e9), ticks = m.ticks + 1)
      else ticked
    case Msg.DurationSet(s) => m.copy(duration = s)
    case Msg.Reset          => m.copy(elapsed = 0.0)

  // ---- view ------------------------------------------------------------------------
  final case class Ui(
      win: Window,
      elapsed: Widget[fltk.Progress],
      elapsedLabel: Frame,
      slider: Widget[fltk.Slider],
      resetBtn: Button,
      mvu: Mvu[Model]
  )

  def view(bar: Widget[fltk.Progress], label: Frame)(prev: Option[Model], m: Model): IO[Unit] =
    bar.gui.exec {
      bar.core.maximum = m.duration
      bar.core.value = m.elapsed
      // As in the core version, only ticks update the label (Reset doesn't).
      if prev.forall(_.ticks != m.ticks) && m.ticks > 0 then label.core.label = f"${m.elapsed}%.1fs"
    }

  private def label(text: String) = fltk.Frame(0, 0, 0, 0, text).withAlign(Align.Inside | Align.Left)
  // go-fltk's NewFlex keeps FLTK's gap 0; ours starts with Rust's 5 px.
  private def row() = { val r = fltk.Flex(0, 0, 0, 0).row(); r.pad = 0; r }

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _       <- Resource.eval(gui.setScheme(Scheme.Gtk))
      win     <- gui.window(LabelWidth + Width + Padding * 2, Height * 4 + Padding * 5, "Timer")
      col     <- win.child {
                   val c = fltk.Flex(Padding, Padding, LabelWidth + Width, Height * 4 + Padding * 3).column()
                   c.setPad(Padding); c
                 }
      row1    <- col.child(row())
      l1      <- row1.child(label("Elapsed Time:"))
      elapsed <- row1.child { val p = fltk.Progress(0, 0, 0, 0); p.selectionColor = Color.Blue; p.maximum = DurationDefault; p }
      _       <- Resource.eval(row1.exec(_.fixed(l1.core, LabelWidth)))
      elLabel <- col.child(label("0.0s"))
      row2    <- col.child(row())
      l2      <- row2.child(label("Duration:"))
      slider  <- row2.child {
                   val s = fltk.Slider(0, 0, 0, 0).withType(fltk.SliderType.Horizontal.code)
                   s.value = DurationDefault; s.maximum = DurationMaximum; s
                 }
      _       <- Resource.eval(row2.exec(_.fixed(l2.core, LabelWidth)))
      reset   <- col.child(fltk.Button(0, 0, 0, 0, "Reset"))
      _       <- Resource.eval(win.show)
      durs    <- slider.subscribeCallbacks(s => Msg.DurationSet(s.value))
      resets  <- reset.subscribeCallbacks(_ => Msg.Reset)
      ticks    = Stream.fixedRate[IO](100.millis).evalMap(_ => IO(Msg.Tick(System.nanoTime())))
      t0      <- Resource.eval(IO(System.nanoTime()))
      mvu     <- Mvu(Model(t0, DurationDefault, 0.0, 0), ticks.merge(durs).merge(resets))(update)(view(elapsed, elLabel))
    yield Ui(win, elapsed, elLabel, slider, reset, mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    // the elapsed time stops at the duration, and resumes from there when
    // the duration is raised (times in ns)
    val full = update(update(Model(0L, 0.6, 0.5, 0), Msg.Tick(300000000L)), Msg.Tick(400000000L))
    val more = update(update(full, Msg.DurationSet(1.0)), Msg.Tick(500000000L))
    for
      _ <- Check(full.elapsed == 0.6, s"elapsed ${full.elapsed} at the duration")
      _ <- Check(math.abs(more.elapsed - 0.7) < 1e-9, s"elapsed ${more.elapsed} after raising the duration")
      _ <- slider.exec { s => s.value = 0.6; s.doCallback() }
      _ <- Check.eventually(elapsed.exec(_.maximum).flatMap(m => Check(math.abs(m - 0.6) < 1e-6, s"max $m"))) // Fl_Progress stores floats
      _ <- resetBtn.click
      _ <- gui.exec {
             val (e, s) = (elapsed.core, slider.core)
             assert(e.x == Padding + LabelWidth && s.x == Padding + LabelWidth, s"rows gap: bar x=${e.x}, slider x=${s.x}")
           }
      // ~0.7s after Reset with a 0.6s duration: the bar filled up and stopped
      // (the core version checks this in finalCheck, at the deadline).
      _ <- IO.sleep(700.millis)
      m <- mvu.model
      v <- gui.exec((elapsed.core.value, elapsedLabel.core.label))
      _ <- Check(m.ticks >= 3, s"only ${m.ticks} ticks arrived")
      _ <- Check(m.elapsed == 0.6 && math.abs(v._1 - 0.6) < 1e-6, s"elapsed ${m.elapsed}, bar ${v._1}")
      _ <- Check(v._2.endsWith("s"), v._2)
    yield ()
