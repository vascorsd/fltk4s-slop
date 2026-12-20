// Ported from FLTK `test/buttons.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/buttons.cxx
//   Copyright 1998-2022 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/Buttons.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}
import cats.syntax.all.*

import fltk.effect.*
import harness.Check

/** FLTK test/buttons.cxx: one of each button class (plain, return, repeat,
  * round, light, check), a compact keypad group and a scheme chooser. No
  * program logic: the widgets are resources, the scheme chooser is a widget
  * with its own behaviour (like FLTK's Fl_Scheme_Choice).
  */
object Buttons extends harness.FpExample:
  def name    = "fltktest/buttons"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/Buttons.scala")

  final case class Ui(window: Window, all: Seq[Widget[fltk.ButtonExt]], kp: Seq[Button], schemeChoice: Widget[fltk.Choice])

  def ui(gui: Gui): Resource[IO, Ui] =
    def b[B <: fltk.ButtonExt](window: Window, make: => B, tip: String) =
      window.child { val x = make; x.tooltip = tip; x }
    for
      window <- gui.window(420, 170, "buttons")
      b1 <- b(window, fltk.Button(10, 10, 130, 30, "Fl_Button"), "Fl_Button")
      b2 <- b(window, fltk.ReturnButton(150, 10, 160, 30, "Fl_Return_Button"), "Fl_Return_Button")
      b3 <- b(window, fltk.RepeatButton(10, 50, 130, 30, "Fl_Repeat_Button"), "Fl_Repeat_Button")
      b4 <- b(window, fltk.RoundButton(150, 50, 160, 30, "Fl_Round_Button"), "Fl_Round_Button")
      b5 <- b(window, fltk.LightButton(10, 90, 130, 30, "Fl_Light_Button"), "Fl_Light_Button")
      b6 <- b(window, fltk.CheckButton(150, 90, 160, 30, "Fl_Check_Button"), "Fl_Check_Button")
      keypad <- window.child(fltk.Group(320, 10, 90, 120))
      // keypad buttons 0..10 ("." is 10), created in the original's order
      keys = Seq((7, 320, 10, 30, "7"), (8, 350, 10, 30, "8"), (9, 380, 10, 30, "9"),
                 (4, 320, 40, 30, "4"), (5, 350, 40, 30, "5"), (6, 380, 40, 30, "6"),
                 (1, 320, 70, 30, "1"), (2, 350, 70, 30, "2"), (3, 380, 70, 30, "3"),
                 (0, 320, 100, 60, "0"), (10, 380, 100, 30, "."))
      made <- keys.traverse { (i, x, y, w, l) =>
                keypad.child { val k = fltk.Button(x, y, w, 30, l); k.compact = true; k.selectionColor = Color.Selection; k }.map(i -> _)
              }
      // Add a scheme choice widget for easier testing. Position the widget at
      // the right window border so the menu popup doesn't cover the check boxes etc.
      sc <- window.child { val c = FlSchemeChoice(180, 130, 130, 30, "Active FLTK Scheme:"); c.tooltip = "Fl_Scheme_Choice"; c }
      _  <- Resource.eval(window.exec { w => w.resizable(w); w.sizeRange(320, 130) } >> window.show)
    yield Ui(window, Seq(b1, b2, b3, b4, b5, b6), made.sortBy(_._1).map(_._2), sc)

  def awaitDone(ui: Ui): IO[Unit] = ui.window.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    import fltk.App
    def shown = gui.exec((schemeChoice.core.choice, App.scheme))
    def showsScheme(s: (Option[String], fltk.Scheme)) = s._1.contains(FlSchemeChoice.schemes.find(_._2 == s._2).get._1)
    for
      tips <- gui.exec(all.map(_.core.tooltip))
      _ <- Check(tips == Seq("Fl_Button", "Fl_Return_Button", "Fl_Repeat_Button", "Fl_Round_Button", "Fl_Light_Button", "Fl_Check_Button"), tips.toString)
      // FLTK's Fl_Light_Button constructor makes it a toggle button, and the round
      // and check buttons inherit that; the other three are push buttons
      types <- gui.exec(all.map(_.core.typeCode))
      (push, toggle) = (fltk.ButtonType.Normal.code, fltk.ButtonType.Toggle.code)
      _ <- Check(types == Seq(push, push, push, toggle, toggle, toggle), s"button types $types")
      k <- gui.exec(kp.forall(b => b.core.compact && b.core.selectionColor == Color.Selection))
      _ <- Check(k && kp.size == 11, "keypad not compact")
      // the scheme choice shows the current scheme and changes it
      s0 <- shown
      _ <- Check(showsScheme(s0), s"scheme choice shows ${s0._1}, scheme is ${s0._2}")
      _ <- (for
             _ <- schemeChoice.exec { c => c.value = 1; c.doCallback() } // plastic
             s <- gui.exec(App.scheme)
             _ <- Check(s == fltk.Scheme.Plastic, s"scheme is $s")
             _ <- schemeChoice.exec { c => c.value = 3; c.doCallback() } // gleam
             s <- gui.exec(App.scheme)
             _ <- Check(s == fltk.Scheme.Gleam, s"scheme is $s")
           yield ()).guarantee(gui.exec(App.setScheme(s0._2)))
      _ <- schemeChoice.exec(FlSchemeChoice.initValue)
      s1 <- shown
      _ <- Check(showsScheme(s1), s"scheme choice shows ${s1._1}")
    yield ()
