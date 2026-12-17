// Ported from fltk-rs `fltk/examples/wizard.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/wizard.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/Wizard.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Ref, Resource}
import cats.effect.std.Supervisor
import cats.syntax.all.*
import fs2.concurrent.SignallingRef

import fltk.{Group, Pack, PackType}
import fltk.effect.*
import harness.Check

/** fltk-rs examples/wizard.rs: a button opens a window with a three-page
  * Wizard. Each click on "Show wizard" builds a new wizard window (as in the
  * core version); its navigation buttons' clicks are streams, run for the
  * life of the program. Every window made is deleted when the program ends.
  */
object Wizard extends harness.FpExample:
  def name    = "rs/wizard"
  def mirrors = Some("examples/upstream/src/main/scala/rs/Wizard.scala")

  final case class WizardUi(wizard: Widget[fltk.Wizard], pages: List[Group], nav: List[Button])

  final case class Ui(win: Window, showBut: Button, latest: SignallingRef[IO, Option[WizardUi]], failed: IO[Nothing])

  /** Builds a wizard window and shows it. GUI thread. */
  private def buildWizard(gui: Gui): (fltk.Window, WizardUi) =
    fltk.Group.unparented {
      val win = fltk.Window().withSize(400, 300).withLabel("Wizard")
      val wizard = fltk.Wizard().withSize(400, 300)
      val grp1 = Group().sizeOf(wizard)
      val but1 = fltk.Button().withSize(80, 40).centerOf(wizard).withLabel("next")
      grp1.end()
      val grp2 = Group().sizeOf(wizard)
      val pack = Pack().withSize(160, 40).centerOf(grp2)
      pack.packType = PackType.Horizontal
      val but2 = fltk.Button().withSize(80, 0).centerOf(wizard).withLabel("previous")
      val but3 = fltk.Button().withSize(80, 0).centerOf(wizard).withLabel("next")
      pack.end()
      grp2.end()
      val grp3 = Group().sizeOf(wizard)
      val but4 = fltk.Button().withSize(80, 40).centerOf(wizard).withLabel("previous")
      grp3.end()
      wizard.end()
      win.end()
      win.show()
      (win, WizardUi(gui.wrap(wizard), List(grp1, grp2, grp3), List(but1, but2, but3, but4).map(gui.wrap)))
    }

  /** Shows a new wizard window and runs its buttons until the program ends. */
  private def showWizard(gui: Gui, windows: Ref[IO, List[fltk.Window]], latest: SignallingRef[IO, Option[WizardUi]]): IO[Unit] =
    gui.exec(buildWizard(gui)).flatMap { (win, w) =>
      val wiz = w.wizard
      val actions = List[fltk.Wizard => Unit](_.next(), _.prev(), _.next(), _.prev())
      windows.update(win :: _) >>
        w.nav.zip(actions).traverse((b, act) => b.subscribeCallbacks(_ => act)).use { streams =>
          latest.set(Some(w)) >> streams.reduce(_ merge _).foreach(act => wiz.exec(act)).compile.drain
        }
    }

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _       <- Resource.eval(gui.setScheme(Scheme.Gtk))
      windows <- Resource.make(Ref[IO].of(List.empty[fltk.Window]))(
                   _.get.flatMap(ws => gui.exec(ws.foreach(w => if !w.isDeleted then w.delete())))
                 )
      built   <- PortKit.built(gui) {
                   val win = fltk.Window().withSize(400, 300)
                   val showBut = fltk.Button().withSize(160, 40).withLabel("Show wizard").centerOf(win)
                   win.end()
                   (win, gui.wrap(showBut))
                 }
      (win, showBut) = built
      _       <- Resource.eval(win.show)
      latest  <- Resource.eval(SignallingRef[IO].of(Option.empty[WizardUi]))
      shows   <- showBut.subscribeCallbacks(_ => ())
      running <- Supervisor[IO]
      failed  <- harness.Logic(shows.foreach(_ => running.supervise(showWizard(gui, windows, latest)).void).compile.drain)
    yield Ui(win, showBut, latest, failed)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    for
      _ <- ui.showBut.click
      w <- ui.latest.discrete.collectFirst { case Some(w) => w }.compile.lastOrError
      List(b1, b2, b3, b4) = w.nav: @unchecked
      pages = w.pages
      page  = w.wizard.exec(_.index)
      pageIs = (n: Int, extra: fltk.Wizard => Boolean) =>
                 Check.eventually(w.wizard.exec(z => (z.index, extra(z))).flatMap(r => Check(r == (Some(n), true), s"page ${r._1}")))
      p <- page
      _ <- Check(p == Some(0), s"page $p")
      _ <- b1.click >> pageIs(1, _ => pages(1).visible && !pages(0).visible)
      _ <- b3.click >> pageIs(2, _ => true)
      _ <- b4.click >> b2.click >> pageIs(0, _ => true)
      p <- w.wizard.exec { z => z.prev(); z.index }
      _ <- Check(p == Some(0), "prev on the first page stays")
      c <- w.wizard.exec { z => z.setIndex(2); z.currentWidget.contains(pages(2)) }
      _ <- Check(c)
    yield ()
