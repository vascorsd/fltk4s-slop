// Ported from FLTK `test/iconize.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/iconize.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/Iconize.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}

import cats.syntax.all.*

import fltk.effect.*
import harness.{Check, Logic}

/** FLTK test/iconize.cxx: a control window whose buttons hide, iconize and
  * show an empty main window (and show the control window itself). The
  * buttons are one stream of commands; closing the control window ends the
  * program.
  */
object Iconize extends harness.FpExample:
  def name    = "fltktest/iconize"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/Iconize.scala")

  enum Cmd:
    case Hide, Iconize, Show, ShowThis

  final case class Ui(mainw: Window, control: Window, buttons: Seq[Button], handled: fs2.concurrent.SignallingRef[IO, Int], logic: IO[Nothing])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      mainw   <- gui.window(200, 200, "iconize")
      _       <- Resource.eval(mainw.show)
      control <- gui.window(120, 120, "")
      buttons <- List((0, "hide()"), (30, "iconize()"), (60, "show()"), (90, "show this"))
                   .traverse((y, l) => control.button(0, y, 120, 30, l))
      _       <- Resource.eval(control.show)
      cmds    <- buttons.zip(Cmd.values).traverse((b, c) => b.subscribeCallbacks(_ => c)).map(_.reduce(_ merge _))
      handled <- Resource.eval(fs2.concurrent.SignallingRef[IO].of(0))
      logic   <- Logic(cmds.foreach { cmd =>
                   gui.exec {
                     cmd match
                       case Cmd.Hide     => mainw.core.hide()
                       case Cmd.Iconize  => mainw.core.iconize()
                       case Cmd.Show     => mainw.core.show()
                       case Cmd.ShowThis => control.core.show()
                   } >> handled.update(_ + 1)
                 }.compile.drain)
    yield Ui(mainw, control, buttons, handled, logic)

  // the control window's callback ends the program (core: exit(0)); the main
  // window just hides when closed (FLTK's default)
  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.control.closeRequested, ui.logic).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    val Seq(hide, iconize, show, showThis) = buttons: @unchecked
    def run(b: Button) = handled.get.flatMap(n => b.click >> handled.waitUntil(_ > n))
    for
      _ <- run(hide)
      s <- mainw.exec(_.shown)
      _ <- Check(!s, "hide() didn't hide")
      _ <- run(show)
      s <- mainw.exec(w => w.shown && w.visible)
      _ <- Check(s, "show() didn't show")
      _ <- run(iconize)
      s <- mainw.exec(_.shown)
      _ <- Check(s, "an iconized window is still shown()")
      _ <- run(show) // de-iconizes
      s <- mainw.exec(_.shown)
      _ <- Check(s)
      _ <- run(showThis)
      s <- control.exec(_.shown)
      _ <- Check(s)
    yield ()
