// Ported from fltk-rs `fltk/examples/counter2.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/counter2.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/Counter2.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}

import fltk.effect.*
import harness.{Check, Mvu}

/** fltk-rs examples/counter2.rs: the counter driven by messages. Rust's
  * channel + `app.wait()` loop is the merged stream of the two buttons'
  * messages; the loop body is `update`.
  */
object Counter2 extends harness.FpExample:
  def name    = "rs/counter2"
  def mirrors = Some("examples/upstream/src/main/scala/rs/Counter2.scala")

  enum Message:
    case Increment, Decrement

  def update(count: Int, msg: Message): Int = msg match
    case Message.Increment => count + 1
    case Message.Decrement => count - 1

  final case class Ui(win: Window, butInc: Button, frame: Frame, butDec: Button, mvu: Mvu[Int])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      win    <- gui.window(fltk.Window().withSize(160, 200).withLabel("Counter"))
      // Flex.defaultFill(): the window's size (a child here has no current group)
      flex   <- win.child(fltk.Flex(0, 0, 160, 200).column())
      _      <- Resource.eval(flex.exec { f => f.setMargins(30, 40, 30, 40); f.setPad(10) })
      butInc <- flex.child(fltk.Button().withLabel("+"))
      frame  <- flex.child(fltk.Frame().withLabel("0"))
      butDec <- flex.child(fltk.Button().withLabel("-"))
      _      <- Resource.eval(win.show)
      inc    <- butInc.subscribeCallbacks(_ => Message.Increment)
      dec    <- butDec.subscribeCallbacks(_ => Message.Decrement)
      mvu    <- Mvu(0, inc.merge(dec))(update)((_, count) => frame.setLabel(count.toString))
    yield Ui(win, butInc, frame, butDec, mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      _ <- mvu.after(butInc.click).replicateA_(5)
      _ <- mvu.after(butDec.click)
      l <- frame.label
      _ <- Check(l == "4", s"label '$l'")
    yield ()
