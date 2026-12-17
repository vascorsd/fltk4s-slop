// Ported from fltk-rs `fltk/examples/hello_flex.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/hello_flex.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/HelloFlex.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}

import fltk.effect.*
import harness.Check

/** fltk-rs examples/hello_flex.rs: a button in a column Flex; its clicks,
  * as a stream, set the frame's label.
  */
object HelloFlex extends harness.FpExample:
  def name    = "rs/hello_flex"
  def mirrors = Some("examples/upstream/src/main/scala/rs/HelloFlex.scala")

  final case class Ui(win: Window, frame: Frame, but: Button, failed: IO[Nothing])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      win    <- gui.window(fltk.Window().withSize(400, 300))
      col    <- win.child(fltk.Flex(0, 0, 400, 300).column())
      _      <- Resource.eval(col.exec(_.setMargins(120, 80, 120, 80)))
      frame  <- col.child(fltk.Frame())
      but    <- col.child(fltk.Button().withLabel("Click me!"))
      _      <- Resource.eval(col.exec(_.fixed(but.core, 40)))
      _      <- Resource.eval(win.show)
      clicks <- but.subscribeCallbacks(_ => "Hello world")
      failed <- harness.Logic(clicks.through(frame.labels).compile.drain)
    yield Ui(win, frame, but, failed)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      _ <- but.click
      _ <- Check.eventually(frame.label.flatMap(l => Check(l == "Hello world", s"label '$l'")))
      b <- but.exec(b => (b.x, b.y, b.w, b.h))
      (_, y, w, h) = b
      _ <- Check(h == 40 && w == 160 && y + h == 220, s"button $b")
    yield ()
