// Ported from fltk-rs `fltk/examples/messages.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/messages.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/Messages.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}
import cats.syntax.all.*
import fs2.Stream
import scala.concurrent.duration.*

import fltk.effect.*
import harness.{Check, Mvu}

/** fltk-rs examples/messages.rs: a background stream sends a message every
  * second (the core version: a worker thread and a channel); an update loop
  * applies each to a counter that the view puts on a frame.
  */
object Messages extends harness.FpExample:
  def name    = "rs/messages"
  def mirrors = Some("examples/upstream/src/main/scala/rs/Messages.scala")

  enum Message:
    case Increment(step: Int)
    case Decrement(step: Int)

  def update(v: Int, msg: Message): Int = msg match
    case Message.Increment(step) => v + step
    case _                       => v

  final case class Ui(win: Window, frame: Frame, inbox: PortKit.Inbox[Message], mvu: Mvu[Int])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      win   <- gui.window(fltk.Window().withSize(400, 300))
      frame <- win.frame(0, 0, 400, 300, "0")
      _     <- Resource.eval(win.show)
      inbox <- PortKit.Inbox[Message]
      ticks  = Stream.awakeEvery[IO](1.second).as(Message.Increment(2))
      mvu   <- Mvu(0, ticks.merge(inbox.stream))(update)((prev, v) => if prev.isEmpty then IO.unit else frame.setLabel(v.toString))
    yield Ui(win, frame, inbox, mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.mvu.failed).void

  // The smoke run is ~1s, so also send a burst from other fibers now.
  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    List.fill(3)(ui.inbox.send(Message.Increment(2))).parSequence_ >>
      Check.eventually(ui.frame.label.flatMap { l =>
        val n = l.toInt
        Check(n >= 6 && n % 2 == 0, s"label '$l'")
      })
