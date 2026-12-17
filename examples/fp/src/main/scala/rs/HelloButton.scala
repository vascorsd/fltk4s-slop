// Ported from fltk-rs `fltk/examples/hello_button.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/hello_button.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/HelloButton.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}

import fltk.effect.*
import harness.Check

/** fltk-rs examples/hello_button.rs: the button's clicks, as a stream, set the
  * frame's label.
  */
object HelloButton extends harness.FpExample:
  def name    = "rs/hello_button"
  def mirrors = Some("examples/upstream/src/main/scala/rs/HelloButton.scala")

  final case class Ui(win: Window, frame: Frame, button: Button, failed: IO[Nothing])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      win    <- gui.window(fltk.Window(100, 100, 400, 300, "Hello from rust"))
      frame  <- win.frame(0, 0, 400, 200)
      button <- win.button(160, 210, 80, 40, "Click me!")
      _      <- Resource.eval(win.show)
      clicks <- button.subscribeCallbacks(_ => "Hello World!")
      failed <- harness.Logic(clicks.through(frame.labels).compile.drain)
    yield Ui(win, frame, button, failed)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    ui.button.click >>
      Check.eventually(ui.frame.label.flatMap(l => Check(l == "Hello World!", s"label is '$l'")))
