// Ported from FLTK `test/wizard.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/wizard.cxx
//   The file has no copyright line; FLTK is Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/Wizard.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}

import cats.syntax.all.*

import fltk.effect.*
import harness.{Check, Mvu}

/** FLTK test/wizard.cxx: an Fl_Wizard with three labelled panels and
  * "Prev Panel" / "Next Panel" buttons that wrap around at either end. The
  * model is the panel's index; the view shows that panel.
  */
object Wizard extends harness.FpExample:
  def name    = "fltktest/wizard"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/Wizard.scala")

  /** Panel: an engraved group showing its label in the middle. */
  def panel(x: Int, y: Int, w: Int, h: Int, c: Color, t: String): fltk.Group =
    val p = fltk.Group(x, y, w, h, t)
    p.align = Align.Inside | Align.Center
    p.box = BoxType.EngravedBox
    p.labelColor = c
    p.labelSize = 20
    p.end()
    p

  enum Msg:
    case Next, Prev

  /** The panel shown, 0 to 2; next and prev wrap around. */
  def update(panel: Int, msg: Msg): Int = msg match
    case Msg.Next => (panel + 1) % 3
    case Msg.Prev => (panel + 2) % 3

  final case class Ui(window: Widget[fltk.PlainWindow], wizard: Widget[fltk.Wizard], panels: Seq[Widget[fltk.Group]],
      prevButton: Button, nextButton: Button, mvu: Mvu[Int])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      window <- gui.window(fltk.PlainWindow(300, 165, "Fl_Wizard test"))
      wizard <- window.child(fltk.Wizard(5, 5, 290, 100))
      p1     <- wizard.child(panel(5, 5, 290, 100, Color.Red, "Panel 1"))
      p2     <- wizard.child(panel(5, 5, 290, 100, Color.Magenta, "Panel 2"))
      p3     <- wizard.child(panel(5, 5, 290, 100, Color.Blue, "Panel 3"))
      buttons <- window.child { val g = fltk.Group(5, 110, 290, 50); g.box = BoxType.EngravedBox; g }
      prev   <- buttons.child { val b = fltk.Button(15, 120, 110, 30, "@< Prev Panel"); b.align = Align.Inside | Align.Center | Align.Left; b }
      next   <- buttons.child { val b = fltk.Button(175, 120, 110, 30, "Next Panel @>"); b.align = Align.Inside | Align.Center | Align.Right; b }
      _      <- Resource.eval(window.show)
      panels  = Seq(p1, p2, p3)
      nexts  <- next.subscribeCallbacks(_ => Msg.Next)
      prevs  <- prev.subscribeCallbacks(_ => Msg.Prev)
      mvu    <- Mvu(0, nexts.merge(prevs))(update)((_, i) => wizard.exec(_.value = panels(i).core))
    yield Ui(window, wizard, panels, prev, next, mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.window.closeRequested, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    def current = wizard.exec(_.value.map(_.label).getOrElse("none"))
    def shown   = gui.exec(panels.map(_.core).filter(_.visible).map(_.label))
    def press(b: Button) = mvu.after(b.click) >> current
    for
      c <- current
      s <- shown
      _ <- Check(c == "Panel 1" && s == Seq("Panel 1"), s"start: $c, shown $s")
      forward <- List.fill(4)(press(nextButton)).sequence
      _ <- Check(forward == Seq("Panel 2", "Panel 3", "Panel 1", "Panel 2"), s"next: $forward")
      back <- List.fill(3)(press(prevButton)).sequence
      _ <- Check(back == Seq("Panel 1", "Panel 3", "Panel 2"), s"prev: $back")
      s <- shown
      _ <- Check(s == Seq("Panel 2"), s"shown $s")
      st <- gui.exec((panels(2).core.labelColor, panels(2).core.labelSize))
      _ <- Check(st == (Color.Blue, 20), "panel style")
    yield ()
