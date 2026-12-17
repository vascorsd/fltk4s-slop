// Regression tests for the fltk-effect layer, written for this repo. No copyright
// is claimed; CC0-1.0 (LICENSE). See docs/FP-VS-CORE.md, "Changes to fltk-effect".

package regress

import cats.effect.{IO, Resource}

import fltk.effect.*
import harness.Check

/** A subwindow made with `child` is shown with its parent, as in core
  * (where it's created inside the parent). `child` used to create every
  * widget parentless and add it afterwards, and FLTK marks a window created
  * without a parent hidden (`Fl_Window`: `if (!parent()) clear_visible()`):
  * the subwindow then stayed hidden when its parent was shown, and the
  * keyboard focus went to the subwindow instead of the widget in it (found
  * by the fp version of fltktest/doublebuffer, whose screenshot differed).
  */
object EffectChildWindow extends EffectRegression:
  def name = "regress/effect_child_window"

  def selfTest(gui: Gui, ui: Basic): IO[Unit] =
    val made =
      for
        w <- gui.window(200, 100, "child window")
        s <- w.child(fltk.DoubleWindow(10, 10, 80, 80, ""))
        b <- s.button(10, 10, 60, 25, "in sub")
        _ <- Resource.eval(w.show)
      yield (s, b)
    made.use { (s, b) =>
      for
        v <- s.exec(x => (x.parent.isDefined, x.visible))
        _ <- Check(v == (true, true), s"subwindow (has parent, visible): $v")
        _ <- Check.eventually(s.exec(_.shown).flatMap(on => Check(on, "the subwindow isn't shown with its parent")))
        _ <- Check.eventually(b.exec(_.visibleR).flatMap(on => Check(on, "the button in it isn't visible")))
      yield ()
    }
