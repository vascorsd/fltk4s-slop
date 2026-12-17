// Ported from zfltk `examples/threadawake.zig`
//   https://github.com/MoAlyousef/zfltk/blob/e73965b6ea4bfc41b8f216d3653358569eef4a52/examples/threadawake.zig
//   Copyright (c) 2021 Mohammed Alyousef. MIT: examples/upstream/licenses/zfltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/zfltk/ThreadAwake.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package zfltk

import cats.effect.{IO, Resource}
import fs2.Stream
import scala.concurrent.duration.*

import fltk.effect.*
import harness.{Check, Mvu}

/** zfltk examples/threadawake.zig (MIT, Mohammed Alyousef): a worker thread
  * animates a label every 10ms.
  *
  * Here the "thread" is a 10 ms tick stream started by the button (each click
  * starts another one, as each click starts a thread in Zig); the model is
  * the counter and the label colour, the view puts them on the box.
  */
object ThreadAwake extends harness.FpExample:
  def name    = "zfltk/thread_awake"
  def mirrors = Some("examples/upstream/src/main/scala/zfltk/ThreadAwake.scala")

  /** @param count ticks so far; `rgb` the label colour; `lighten` its direction */
  final case class Model(count: Int, rgb: (Int, Int, Int), lighten: Boolean)

  // Like zfltk's lighten(4)/darken(4): step the RGB components.
  def tick(m: Model): Model =
    val lighten = if m.rgb == (255, 255, 255) then false else if m.rgb == (0, 0, 0) then true else m.lighten
    val d       = if lighten then 4 else -4
    def c(v: Int) = math.max(0, math.min(255, v + d))
    val (r, g, b) = m.rgb
    Model(m.count + 1, (c(r), c(g), c(b)), lighten)

  final case class Ui(win: Window, but: Button, mybox: Frame, mvu: Mvu[Model])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _      <- Resource.eval(gui.setScheme(Scheme.Oxy))
      win    <- gui.window(400, 300, "Thread awake")
      but    <- win.child { val b = fltk.Button(120, 220, 160, 40, "Start threading!"); b.visibleFocus = false; b }
      mybox  <- win.child { val f = fltk.Frame(10, 10, 380, 180, "Hello!\n "); f.labelSize = 48; f }
      _      <- Resource.eval(win.show)
      clicks <- but.subscribeCallbacks(_ => ())
      ticks   = clicks.map(_ => Stream.awakeEvery[IO](10.millis).as(())).parJoinUnbounded
      rgb    <- Resource.eval(mybox.exec(_.labelColor.toRgb))
      mvu    <- Mvu(Model(0, rgb, true), ticks)((m, _) => tick(m)) {
                  case (None, _) => IO.unit
                  case (Some(prev), m) =>
                    mybox.exec { box =>
                      box.label = s"Hello!\n${prev.count}" // the count when the tick started, as in Zig
                      val (r, g, b) = m.rgb
                      box.labelColor = Color.rgb(r, g, b)
                    }
                }
    yield Ui(win, but, mybox, mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    // the core version checks in finalCheck, at the smoke deadline
    for
      _ <- but.click
      _ <- Check.eventually(mvu.model.flatMap(m => Check(m.count >= 10, s"only ${m.count} updates applied")))
      _ <- mybox.exec { b =>
             assert(b.label.startsWith("Hello!\n") && b.label.drop(7).toInt > 0, b.label)
             assert(b.labelColor.isRgb, "label color not stepped")
           }
    yield ()
