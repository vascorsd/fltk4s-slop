// Ported from FLTK `test/twowin.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/twowin.cxx
//   Copyright 1998-2015 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/TwoWin.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}

import fltk.effect.*
import harness.{Check, Logic}

/** FLTK test/twowin.cxx: two windows, each with a button and an input. The
  * button in one window moves the keyboard focus to the input in the other:
  * each button's clicks are a stream that does that.
  */
object TwoWin extends harness.FpExample:
  def name    = "fltktest/two_win"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/TwoWin.scala")

  final case class Ui(win1: Widget[fltk.DoubleWindow], win2: Widget[fltk.DoubleWindow], bb1: Button, bb2: Button,
      b1: Widget[fltk.Input], b2: Widget[fltk.Input], focusMoves: fs2.concurrent.SignallingRef[IO, Int], logic: IO[Nothing])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      win1 <- gui.window(fltk.DoubleWindow(200, 200, ""))
      bb1  <- win1.button(10, 10, 100, 100, "b1")
      b1   <- win1.child(fltk.Input(10, 150, 100, 25))
      _    <- Resource.eval(win1.setLabel("win1"))
      win2 <- gui.window(fltk.DoubleWindow(200, 200, ""))
      bb2  <- win2.button(10, 10, 100, 100, "b2")
      b2   <- win2.child(fltk.Input(10, 150, 100, 25))
      _    <- Resource.eval(win2.setLabel("win2"))
      _    <- Resource.eval(gui.exec { win1.core.setPos(200, 200); win2.core.setPos(400, 200) })
      _    <- Resource.eval(win1.show >> win2.show)
      // each button's clicks move the focus to the other window's input
      to2  <- bb1.subscribeCallbacks(_ => b2)
      to1  <- bb2.subscribeCallbacks(_ => b1)
      moves <- Resource.eval(fs2.concurrent.SignallingRef[IO].of(0))
      logic <- Logic(to2.merge(to1).foreach(i => i.exec(_.takeFocus()) >> moves.update(_ + 1)).compile.drain)
    yield Ui(win1, win2, bb1, bb2, b1, b2, moves, logic)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(IO.race(ui.win1.closeRequested, ui.win2.closeRequested), ui.logic).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    def click(b: Button) = focusMoves.get.flatMap(n => b.click >> focusMoves.waitUntil(_ > n))
    def focusOn(i: Widget[fltk.Input]) = gui.exec(fltk.App.focus.exists(_.widgetPtr == i.core.widgetPtr))
    for
      p <- gui.exec((win1.core.x, win2.core.x))
      _ <- Check(p == (200, 400), s"positions $p")
      _ <- click(bb1)
      f <- focusOn(b2)
      _ <- Check(f, "b1 didn't move the focus to win2's input")
      _ <- click(bb2)
      f <- focusOn(b1)
      _ <- Check(f, "b2 didn't move the focus to win1's input")
    yield ()
