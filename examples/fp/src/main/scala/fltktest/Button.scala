// Ported from FLTK `test/button.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/button.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/Button.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Ref, Resource}
import fs2.Stream

import fltk.effect.*
import harness.{Check, Logic}

/** FLTK test/button.cxx: three buttons with keyboard shortcuts in their
  * labels (`&`): Beep beeps, "no op" does nothing, Exit quits. Beep is a
  * stream of clicks that beeps and counts; Exit ends the program.
  */
object Button extends harness.FpExample:
  def name    = "fltktest/button"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/Button.scala")

  final case class Ui(window: Window, b1: Button, b2: Button, b3: Button, beeps: Ref[IO, Int], exit: IO[Unit], logic: IO[Nothing])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      window <- gui.window(320, 65, "button")
      b1     <- window.button(20, 20, 80, 25, "&Beep")
      b2     <- window.button(120, 20, 80, 25, "&no op")
      b3     <- window.button(220, 20, 80, 25, "E&xit")
      _      <- Resource.eval(window.show)
      // (the disabled `#if 0` Fl::add_fd(0, stdin_cb) test is left out)
      beeps  <- Resource.eval(Ref[IO].of(0))
      clicks <- b1.subscribeCallbacks(_ => ())
      exits  <- b3.subscribeCallbacks(_ => ())
      logic  <- Logic(clicks.foreach(_ => gui.exec(fltk.Dialog.beep()) >> beeps.update(_ + 1)).compile.drain)
    yield Ui(window, b1, b2, b3, beeps, exits.head.compile.drain, logic)

  // Exit ends the program (core: exit(0))
  def awaitDone(ui: Ui): IO[Unit] = IO.race(IO.race(ui.window.closeRequested, ui.exit), ui.logic).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      _ <- b1.click
      _ <- Check.eventually(beeps.get.flatMap(n => Check(n == 1, "Beep didn't run")))
      _ <- b2.click // no callback of its own: FLTK's default does nothing
      _ <- IO.cede >> gui.exec(())
      n <- beeps.get
      _ <- Check(n == 1, s"$n beeps")
      l <- gui.exec(Seq(b1, b2, b3).map(_.core.label))
      _ <- Check(l == Seq("&Beep", "&no op", "E&xit"), l.toString)
      // (Exit isn't pressed: it ends the program)
    yield ()
