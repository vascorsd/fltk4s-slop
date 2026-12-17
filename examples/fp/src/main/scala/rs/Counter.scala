// Ported from fltk-rs `fltk/examples/counter.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/counter.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/Counter.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}
import fs2.Stream

import fltk.effect.*
import harness.{Check, Mvu}

/** fltk-rs examples/counter.rs: a themed +/- counter in a column Flex, as
  * model (an Int) / update / view.
  */
object Counter extends harness.FpExample:
  def name    = "rs/counter"
  def mirrors = Some("examples/upstream/src/main/scala/rs/Counter.scala")

  enum Msg:
    case Inc, Dec

  def update(count: Int, msg: Msg): Int = msg match
    case Msg.Inc => count + 1
    case Msg.Dec => count - 1

  final case class Ui(win: Window, butInc: Button, frame: Frame, butDec: Button, mvu: Mvu[Int])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _      <- Resource.eval(gui.exec {
                  fltk.App.setScheme(Scheme.Gtk)
                  fltk.App.background(0x62, 0x00, 0xee)
                  fltk.App.setVisibleFocus(false)
                })
      win    <- gui.window(fltk.Window().withSize(160, 200).withLabel("Counter"))
      // Rust's Flex::default_fill() sizes it to the current group (the window);
      // a child here has no current group, so it gets the window's size.
      flex   <- win.child(fltk.Flex(0, 0, 160, 200).column())
      _      <- Resource.eval(flex.exec { f => f.setMargins(30, 40, 30, 40); f.setPad(10) })
      butInc <- flex.child(fltk.Button().withLabel("+"))
      frame  <- flex.child(fltk.Frame().withLabel("0"))
      butDec <- flex.child(fltk.Button().withLabel("-"))
      _      <- Resource.eval(win.show)
      // Theming
      _      <- Resource.eval(gui.exec {
                  win.core.color = Color.White
                  val (i, d) = (butInc.core, butDec.core)
                  i.color = Color.fromHex(0x304ffe); i.selectionColor = Color.Green; i.labelSize = 20
                  i.box = BoxType.FlatBox; i.labelColor = Color.White
                  d.color = Color.fromHex(0x2962ff); d.selectionColor = Color.Red; d.box = BoxType.FlatBox
                  d.labelSize = 20; d.labelColor = Color.White
                })
      inc    <- butInc.subscribeCallbacks(_ => Msg.Inc)
      dec    <- butDec.subscribeCallbacks(_ => Msg.Dec)
      mvu    <- Mvu(0, inc.merge(dec))(update)((_, count) => frame.setLabel(count.toString))
    yield Ui(win, butInc, frame, butDec, mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      _ <- mvu.after(butInc.click) >> mvu.after(butInc.click) >> mvu.after(butDec.click)
      l <- frame.label
      _ <- Check(l == "1", s"label '$l'")
      // The Flex laid the three children out in a column inside the margins.
      _ <- gui.exec {
             val (i, f, d) = (butInc.core, frame.core, butDec.core)
             assert(i.x == 30 && i.w == 100, s"inc at x=${i.x} w=${i.w}")
             assert(f.y >= i.y + i.h && d.y >= f.y + f.h, "not a column")
             assert(d.y + d.h == 160, s"dec bottom ${d.y + d.h}")
           }
    yield ()
