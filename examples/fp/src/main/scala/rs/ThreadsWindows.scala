// Ported from fltk-rs `fltk/examples/threads_windows.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/threads_windows.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/ThreadsWindows.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Ref, Resource}
import cats.effect.std.Supervisor
import scala.concurrent.duration.*

import fltk.HelpView
import fltk.effect.*
import harness.{Check, Mvu}

/** fltk-rs examples/threads_windows.rs: buttons start background work (here
  * fibers, not threads) that reports back with messages; an update loop
  * applies them to a model that the view puts on the counter and, for the
  * text messages, on a second window with a HelpView.
  *
  * As in the core version, the worker delay (1s upstream) can be shortened
  * by the smoke test.
  */
object ThreadsWindows extends harness.FpExample:
  def name    = "rs/threads_windows"
  def mirrors = Some("examples/upstream/src/main/scala/rs/ThreadsWindows.scala")

  enum Message:
    case Increment, Decrement, Activate, Deactivate
    case Msg(text: String)

  /** @param messages how many text messages arrived (each one shows the window) */
  final case class Model(count: Int, active: Boolean, lastMessage: String, messages: Int)

  def update(m: Model, msg: Message): Model = msg match
    case Message.Increment  => m.copy(count = m.count + 1)
    case Message.Decrement  => m.copy(count = m.count - 1)
    case Message.Activate   => m.copy(active = true)
    case Message.Deactivate => m.copy(active = false)
    case Message.Msg(t)     => m.copy(lastMessage = t, messages = m.messages + 1)

  final case class Ui(
      win: Window,
      butInc: Button,
      frame: Frame,
      butDec: Button,
      msgWind: Window,
      delay: Ref[IO, FiniteDuration],
      mvu: Mvu[Model]
  )

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      main    <- PortKit.built(gui) {
                   val wind = fltk.Window().withSize(160, 200).withLabel("Counter")
                   val col  = fltk.Flex().withSize(120, 140).centerOf(wind).column()
                   col.setSpacing(10)
                   val butInc = fltk.Button().withLabel("+")
                   val frame  = fltk.Frame().withLabel("0")
                   val butDec = fltk.Button().withLabel("-")
                   col.end()
                   wind.end()
                   (wind, (gui.wrap(butInc), gui.wrap(frame), gui.wrap(butDec)))
                 }
      (win, (butInc, frame, butDec)) = main
      _       <- Resource.eval(win.show)
      msgs    <- PortKit.built(gui) {
                   val msgWind = fltk.Window().withSize(120, 100).withLabel("Message")
                   val msgview = HelpView().withSize(120, 100)
                   msgview.align = Align.Center
                   msgWind.end()
                   (msgWind, gui.wrap(msgview))
                 }
      (msgWind, msgview) = msgs
      delay   <- Resource.eval(Ref[IO].of(1000.millis))
      inbox   <- PortKit.Inbox[Message]
      workers <- Supervisor[IO]
      // a click: deactivate now, report later
      work     = (result: Message, text: String) =>
                   inbox.send(Message.Deactivate) >>
                     workers.supervise(
                       delay.get.flatMap(IO.sleep) >> inbox.send(result) >> inbox.send(Message.Msg(text)) >> inbox.send(Message.Activate)
                     ).void
      incs    <- butInc.subscribeCallbacks(_ => ())
      decs    <- butDec.subscribeCallbacks(_ => ())
      clicks   = incs.evalMap(_ => work(Message.Increment, "Incremented"))
                   .merge(decs.evalMap(_ => work(Message.Decrement, "Decremented")))
      mvu     <- Mvu(Model(0, true, "", 0), inbox.stream.concurrently(clicks))(update) { (prev, m) =>
                   gui.exec {
                     frame.core.label = m.count.toString
                     butInc.core.active = m.active
                     butDec.core.active = m.active
                     if prev.exists(_.messages != m.messages) then
                       msgview.core.value = m.lastMessage
                       msgWind.core.show()
                   }
                 }
    yield Ui(win, butInc, frame, butDec, msgWind, delay, mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      _ <- delay.set(100.millis)
      _ <- butInc.click >> butInc.click >> butDec.click
      // the core version checks these at the deadline
      _ <- Check.eventually(for
             m <- mvu.model
             s <- gui.exec((frame.core.label, butInc.core.active && butDec.core.active, msgWind.core.shown))
             _ <- Check(s._1 == "1", s"label '${s._1}'")
             _ <- Check(m.messages == 3, s"${m.messages} of 3 workers reported")
             _ <- Check(s._2, "buttons left inactive")
             _ <- Check(s._3 && (m.lastMessage == "Incremented" || m.lastMessage == "Decremented"), m.lastMessage)
           yield ())
    yield ()
