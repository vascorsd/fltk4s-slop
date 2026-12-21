// Regression tests for the fltk-effect layer, written for this repo. No copyright
// is claimed; CC0-1.0 (LICENSE). See docs/FP-VS-CORE.md, "Changes to fltk-effect".

package regress

import cats.effect.IO

import fltk.effect.*
import harness.Check

/** `View`, `Writes` and `syncValue`: a field is written only when its part
  * of the model changed (always on the first view); writes run in order; and
  * `syncValue` keeps an input's undo history when the text is already there,
  * which a plain `value = ...` clears (`Fl_Input_::static_value`, line 1380).
  */
object EffectView extends EffectRegression:
  def name = "regress/effect_view"

  final case class M(a: Int, b: String)

  def selfTest(gui: Gui, ui: Basic): IO[Unit] =
    ui.group.child(fltk.Input(0, 0, 100, 20)).use { input =>
      var log = Vector.empty[String] // GUI thread
      def view(prev: Option[M], m: M) = View(gui)(
        View.field(prev, m)(_.a)(a => log :+= s"a=$a"),
        View.field(prev, m)(_.b)(b => log :+= s"b=$b"),
      )
      // Type "b" after "a", as an edit FLTK can undo.
      def typed = gui.exec { val i = input.core; i.value = "a"; i.position = 1; i.insert("b"); i.value }
      for
        _     <- view(None, M(1, "x"))
        _     <- view(Some(M(1, "x")), M(1, "y"))
        _     <- view(Some(M(1, "y")), M(1, "y"))
        _     <- view(Some(M(1, "y")), M(2, "y"))
        seen  <- gui.exec(log)
        _     <- Check(seen == Vector("a=1", "b=x", "b=y", "a=2"), s"writes $seen")
        empty <- IO(View.field(Some(M(1, "y")), M(1, "y"))(_.a)(_ => ()).isEmpty)
        _     <- Check(empty, "an unchanged field made a write")
        // syncValue with the same text keeps the undo; a plain value = doesn't.
        t1    <- typed
        _     <- View(gui)(input.syncValue("ab"))
        u1    <- gui.exec { val ok = input.core.undo(); (ok, input.core.value) }
        _     <- Check(t1 == "ab" && u1 == (true, "a"), s"after syncValue: typed $t1, undo $u1")
        _     <- typed
        u2    <- gui.exec { input.core.value = "ab"; val ok = input.core.undo(); (ok, input.core.value) }
        _     <- Check(u2 == (false, "ab"), s"a plain value = kept the undo: $u2 (FLTK changed?)")
        // And it does write a different text.
        _     <- View(gui)(input.syncValue("new"))
        v     <- input.value
        _     <- Check(v == "new", s"syncValue didn't write: $v")
        // With prev: a model whose text didn't change leaves the input alone,
        // even if it shows something else (keystrokes whose messages are
        // still queued); a changed text is written.
        _     <- typed
        _     <- View(gui)(input.syncValue(Some(M(1, "a")), M(2, "a"))(_.b))
        t2    <- input.value
        _     <- View(gui)(input.syncValue(Some(M(1, "a")), M(1, "z"))(_.b))
        t3    <- input.value
        _     <- View(gui)(input.syncValue(None, M(1, "first"))(_.b))
        t4    <- input.value
        _     <- Check((t2, t3, t4) == ("ab", "z", "first"), s"syncValue with prev: $t2, $t3, $t4")
      yield ()
    }
