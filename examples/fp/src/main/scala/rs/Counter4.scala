// Ported from fltk-rs `fltk/examples/counter4.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/counter4.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/Counter4.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Ref, Resource}

import fltk.effect.*
import harness.Check

/** fltk-rs examples/counter4.rs: a model that signals changes with a custom
  * event (40) sent through `App.handleMain`. The model is a `Ref`; the frame's
  * event stream, filtered to that event, reads it and sets the label.
  */
object Counter4 extends harness.FpExample:
  def name    = "rs/counter4"
  def mirrors = Some("examples/upstream/src/main/scala/rs/Counter4.scala")

  private val Changed = Event(40)

  /** The counter; every change is announced to the GUI with the custom event. */
  final class Model(count: Ref[IO, Int], gui: Gui):
    private def change(f: Int => Int): IO[Unit] = count.update(f) >> gui.exec(fltk.App.handleMain(Changed)).void
    def increment: IO[Unit] = change(_ + 1)
    def decrement: IO[Unit] = change(_ - 1)
    def value: IO[Int]      = count.get

  final case class Ui(win: Window, butInc: Button, frame: Frame, butDec: Button, failed: IO[Nothing])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      counter <- Resource.eval(Ref[IO].of(0)).map(Model(_, gui))
      v0      <- Resource.eval(counter.value)
      win     <- gui.window(fltk.Window().withSize(160, 200).withLabel("Counter"))
      flex    <- win.child(fltk.Flex(0, 0, 160, 200).column())
      _       <- Resource.eval(flex.exec { f => f.setMargins(30, 40, 30, 40); f.setPad(10) })
      butInc  <- flex.child(fltk.Button().withLabel("+"))
      frame   <- flex.child(fltk.Frame().withLabel(v0.toString))
      butDec  <- flex.child(fltk.Button().withLabel("-"))
      _       <- Resource.eval(win.show)
      inc     <- butInc.subscribeCallbacks(_ => ())
      dec     <- butDec.subscribeCallbacks(_ => ())
      changed <- frame.subscribeEvents.map(_.filter(_.event == Changed))
      failed  <- harness.Logic(
                   inc.foreach(_ => counter.increment)
                     .merge(dec.foreach(_ => counter.decrement))
                     .merge(changed.foreach(_ => counter.value.flatMap(v => frame.setLabel(v.toString))))
                     .compile.drain)
    yield Ui(win, butInc, frame, butDec, failed)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    butDec.click >> butDec.click >> butInc.click >>
      // The label only changes if the custom event reached the frame.
      Check.eventually(frame.label.flatMap(l => Check(l == "-1", s"label '$l'")))
