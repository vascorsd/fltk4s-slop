// Ported from FLTK `test/windowfocus.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/windowfocus.cxx
//   Copyright 1998-2015 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/WindowFocus.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}

import fltk.effect.*
import harness.{Check, Logic}

/** FLTK test/windowfocus.cxx: typing in the input pops up a second window
  * beside the first; the keyboard focus must stay on the input so typing
  * can go on. The input's edits are a stream; each one pops window2 up.
  */
object WindowFocus extends harness.FpExample:
  def name    = "fltktest/window_focus"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/WindowFocus.scala")

  final case class Ui(win1: Widget[fltk.DoubleWindow], win2: Widget[fltk.DoubleWindow], input1: Input, popups: fs2.concurrent.SignallingRef[IO, Int], logic: IO[Nothing])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      win1   <- gui.window(fltk.DoubleWindow(300, 200, ""))
      _      <- Resource.eval(win1.setLabel("show() focus test"))
      _      <- win1.child {
                  val b = fltk.Frame(10, 10, 280, 130)
                  b.label = "Type something to pop the subwindow up. " +
                    "The focus should stay on the input, " +
                    "and you should be able to continue typing."
                  b.align = Align.Wrap | Align.Left | Align.Inside
                  b
                }
      input1 <- win1.input(10, 150, 150, 25) // FL_WHEN_CHANGED
      win2   <- gui.window(fltk.DoubleWindow(300, 200, ""))
      _      <- Resource.eval(win2.setLabel("window2"))
      _      <- Resource.eval(win1.show)
      edits  <- input1.subscribeCallbacks(_ => ())
      popups <- Resource.eval(fs2.concurrent.SignallingRef[IO].of(0))
      // popup(): beside window 1, then the focus back on the input
      logic  <- Logic(edits.foreach { _ =>
                  gui.exec {
                    val (w1, w2) = (win1.core, win2.core)
                    w2.setPos(w1.x + w1.w, w1.y)
                    w2.show()
                    w2.waitForExpose()
                    val _ = input1.core.takeFocus()
                  } >> popups.update(_ + 1)
                }.compile.drain)
    yield Ui(win1, win2, input1, popups, logic)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win1.closeRequested, ui.logic).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      s <- win2.exec(_.shown)
      _ <- Check(!s, "window2 is up before any typing")
      // type a character: the input's callback (FL_WHEN_CHANGED) pops window2 up
      _ <- popups.get.flatMap(n => input1.exec { i => i.value = "a"; i.doCallback() } >> popups.waitUntil(_ > n))
      r <- gui.exec {
             val (w1, w2) = (win1.core, win2.core)
             (w2.shown && w2.visible, (w2.x, w2.y), (w1.x + w1.w, w1.y), fltk.App.focus.exists(_.widgetPtr == input1.core.widgetPtr))
           }
      _ <- Check(r._1, "typing didn't pop window2 up")
      _ <- Check(r._2 == r._3, s"window2 at ${r._2}, beside window1 is ${r._3}")
      // the focus is on the input right after popup(): this shows only that its
      // take_focus() still works once window2 is shown. Whether the focus stays
      // there once the window system activates window2 depends on this app
      // being the active one, so that isn't checked.
      _ <- Check(r._4, "focus not on the input after the popup")
    yield ()
