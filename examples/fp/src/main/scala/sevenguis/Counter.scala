// Ported from go-fltk `examples/7GUIs/counter/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/7GUIs/counter/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/upstream/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/sevenguis/Counter.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package sevenguis

import cats.effect.{IO, Resource}

import fltk.effect.*
import harness.{Check, Mvu}

/** 7GUIs task 1, Counter (go-fltk examples/7GUIs/counter, MIT): model (an
  * Int) / update / view.
  */
object Counter extends harness.FpExample:
  def name    = "sevenguis/counter"
  def mirrors = Some("examples/upstream/src/main/scala/sevenguis/Counter.scala")

  val Height = 25; val Padding = 5; val Width = 70

  final case class Ui(win: Window, text: Widget[fltk.Output], btn: Button, mvu: Mvu[Int])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _      <- Resource.eval(gui.setScheme(Scheme.Gtk))
      win    <- gui.window(Width * 2 + Padding * 2, Height + Padding * 2, "Counter")
      // go-fltk's Flex starts as FLTK's (column, gap 0); ours as Rust's, so set both.
      row    <- win.child { val r = fltk.Flex(Padding, Padding, Width * 2, Height).row(); r.setPad(Padding); r }
      text   <- row.child(fltk.Output(0, 0, 0, 0))
      btn    <- row.child(fltk.Button(0, 0, 0, 0, "Count"))
      _      <- Resource.eval(win.show)
      clicks <- btn.subscribeCallbacks(_ => ())
      mvu    <- Mvu(0, clicks)((n, _) => n + 1)((_, n) => text.setValue(n.toString))
    yield Ui(win, text, btn, mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      _ <- mvu.after(btn.click).replicateA_(3)
      v <- text.value
      _ <- Check(v == "3", s"'$v'")
      _ <- gui.exec {
             val (t, b) = (text.core, btn.core)
             assert(t.w + b.w + 5 == 140 && b.x == t.x + t.w + 5 && t.h == 25, s"layout ${t.w} ${b.x}")
           }
    yield ()
