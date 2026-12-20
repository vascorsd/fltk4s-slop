// Ported from fltk-rs `fltk/examples/animations.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/animations.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/Animations.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Ref, Resource}
import fs2.Stream
import scala.concurrent.duration.*
import scala.util.Using

import fltk.{App, ImageLoadException, Pixmap}
import fltk.effect.*
import harness.Check

/** fltk-rs examples/animations.rs: a Pixmap label image moved by a repeating
  * timer, here a 16 ms `Stream.fixedRate` that stops once the frame has
  * crossed x = 260 (Rust cancels its timeout there).
  */
object Animations extends harness.FpExample:
  def name    = "rs/animations"
  def mirrors = Some("examples/upstream/src/main/scala/rs/Animations.scala")

  val Pxm: Seq[String] = Seq(
    "50 34 4 1",
    "  c #000000",
    "o c #ff9900",
    "@ c #ffffff",
    "# c None",
    "##################################################",
    "###      ##############################       ####",
    "### ooooo  ###########################  ooooo ####",
    "### oo  oo  #########################  oo  oo ####",
    "### oo   oo  #######################  oo   oo ####",
    "### oo    oo  #####################  oo    oo ####",
    "### oo     oo  ###################  oo     oo ####",
    "### oo      oo                     oo      oo ####",
    "### oo       oo  ooooooooooooooo  oo       oo ####",
    "### oo        ooooooooooooooooooooo        oo ####",
    "### oo     ooooooooooooooooooooooooooo    ooo ####",
    "#### oo   ooooooo ooooooooooooo ooooooo   oo #####",
    "####  oo oooooooo ooooooooooooo oooooooo oo  #####",
    "##### oo oooooooo ooooooooooooo oooooooo oo ######",
    "#####  o ooooooooooooooooooooooooooooooo o  ######",
    "###### ooooooooooooooooooooooooooooooooooo #######",
    "##### ooooooooo     ooooooooo     ooooooooo ######",
    "##### oooooooo  @@@  ooooooo  @@@  oooooooo ######",
    "##### oooooooo @@@@@ ooooooo @@@@@ oooooooo ######",
    "##### oooooooo @@@@@ ooooooo @@@@@ oooooooo ######",
    "##### oooooooo  @@@  ooooooo  @@@  oooooooo ######",
    "##### ooooooooo     ooooooooo     ooooooooo ######",
    "###### oooooooooooooo       oooooooooooooo #######",
    "###### oooooooo@@@@@@@     @@@@@@@oooooooo #######",
    "###### ooooooo@@@@@@@@@   @@@@@@@@@ooooooo #######",
    "####### ooooo@@@@@@@@@@@ @@@@@@@@@@@ooooo ########",
    "######### oo@@@@@@@@@@@@ @@@@@@@@@@@@oo ##########",
    "########## o@@@@@@ @@@@@ @@@@@ @@@@@@o ###########",
    "########### @@@@@@@     @     @@@@@@@ ############",
    "############  @@@@@@@@@@@@@@@@@@@@@  #############",
    "##############  @@@@@@@@@@@@@@@@@  ###############",
    "################    @@@@@@@@@    #################",
    "####################         #####################",
    "##################################################"
  )

  final case class Ui(win: Window, frame: Frame, moves: Ref[IO, Int], failed: IO[Nothing])

  /** One step: moves the frame 5 px right; gives its new x. */
  private def moveImage(frm: Frame): IO[Int] =
    frm.exec { f =>
      f.setPos(f.x + 5, f.y)
      App.redraw()
      f.x
    }

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      win    <- gui.window { val w = fltk.Window().withLabel("timeout").withSize(720, 486); w.centerScreen(); w }
      frame  <- win.child {
                  val f = fltk.Frame(-200, 150, 200, 200, "")
                  Using.resource(Pixmap(Pxm)) { pxm =>
                    pxm.scale(200, 200, proportional = true, canExpand = true)
                    f.image = Some(pxm) // a copy
                  }
                  f
                }
      _      <- Resource.eval(win.setColor(Color.White) >> win.show)
      moves  <- Resource.eval(Ref[IO].of(0))
      failed <- harness.Logic(
                  Stream.fixedRate[IO](16.millis)
                    .evalMap(_ => moveImage(frame) <* moves.update(_ + 1))
                    .takeWhile(_ <= 260, takeFailure = true)
                    .compile.drain)
    yield Ui(win, frame, moves, failed)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      img   <- frame.exec(_.image.map(i => (i.w, i.h)))
      _     <- Check(img.isDefined, "no image")
      _     <- Check(img.contains((200, 136)), s"pixmap is $img, expected 200x136 (50x34 scaled)")
      // a header that promises more lines than given is refused, not read past the end
      short <- gui.exec(scala.util.Try(Pixmap(Pxm.take(10))))
      _     <- Check(short.failed.toOption.exists(_.isInstanceOf[ImageLoadException]), s"short XPM: $short")
      // it stops right after crossing x = 260: (265 - -200) / 5 = 93 moves,
      // about 1.5 s (the core version checks this in finalCheck, at the deadline)
      _     <- Check.eventually(frame.exec(_.x).flatMap(x => Check(x == 265, s"x = $x, expected 265")))
      _     <- IO.sleep(100.millis) // 6 more ticks if it hadn't stopped
      n     <- moves.get
      x     <- frame.exec(_.x)
      _     <- Check(n == 93 && x == 265, s"$n moves, x = $x: didn't stop at 265")
    yield ()
