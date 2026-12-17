// Ported from fltk-rs `fltk/examples/system_fonts.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/system_fonts.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/SystemFonts.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}
import fs2.Stream
import scala.concurrent.duration.*

import fltk.App
import fltk.effect.*
import harness.{Check, Mvu}

/** fltk-rs examples/system_fonts.rs: loads all system fonts and shows each
  * name in its own face, one every half second: a stream of ticks drives the
  * index of the font shown (the core version: a `waitEvent` loop that sleeps).
  */
object SystemFonts extends harness.FpExample:
  def name    = "rs/system_fonts"
  def mirrors = Some("examples/upstream/src/main/scala/rs/SystemFonts.scala")

  /** @param i the font shown (-1: none yet) */
  final case class Model(i: Int, shown: Int)

  def update(n: Int)(m: Model, tick: Unit): Model =
    Model(if m.i + 1 >= n then 0 else m.i + 1, m.shown + 1)

  final case class Ui(win: Window, frame: Frame, fonts: IndexedSeq[String], mvu: Mvu[Model])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      fonts <- Resource.eval(gui.exec { App.init(); App.loadSystemFonts(); App.fonts })
      win   <- gui.window(fltk.Window().withSize(400, 300))
      frame <- win.frame(0, 0, 400, 300)
      _     <- Resource.eval(gui.exec { frame.core.labelSize = 30; win.core.color = Color.White })
      _     <- Resource.eval(win.show)
      _     <- Resource.eval(IO.println(s"The system has ${fonts.length} fonts!\nStarting slideshow!"))
      ticks  = Stream.unit ++ Stream.fixedDelay[IO](500.millis)
      mvu   <- Mvu(Model(-1, 0), ticks)(update(fonts.length)) { (_, m) =>
                 if m.i < 0 then IO.unit
                 else frame.exec { f => f.label = s"[${fonts(m.i)}]"; f.labelFont = Font.byIndex(m.i) }
               }
    yield Ui(win, frame, fonts, mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.mvu.failed).void

  // the core version checks this at the deadline
  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      _ <- Check(fonts.length > 16, s"only ${fonts.length} fonts: system fonts not loaded")
      _ <- Check.eventually(for
             m <- mvu.model
             l <- frame.exec(f => (f.label, f.labelFont.code))
             _ <- Check(m.shown >= 1 && l._1 == s"[${fonts(l._2)}]", s"label '${l._1}'")
           yield ())
    yield ()
