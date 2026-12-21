// Regression tests for the fltk-effect layer, written for this repo. No copyright
// is claimed; CC0-1.0 (LICENSE). See docs/FP-VS-CORE.md, "Changes to fltk-effect".

package regress

import cats.effect.{IO, Ref}
import cats.syntax.all.*
import scala.concurrent.duration.*

import fltk.{MenuFlag, Shortcut}
import fltk.effect.*
import fltk.effect.testkit.{Check, Pixels, User}

/** The test kit itself (`fltk-effect-testkit`): `User.pick` does what
  * choosing a menu item does (a toggle flips, radio items turn each other
  * off, then the callback); `User.answer` presses the dialog's button, not
  * a same-labelled one in another window; `Pixels` reads what a widget
  * draws; `Check.eventually` retries only failed checks.
  */
object EffectTestkit extends EffectRegression:
  def name = "regress/effect_testkit"

  def selfTest(gui: Gui, ui: Basic): IO[Unit] =
    var picked = Vector.empty[String] // GUI thread
    val menu = ui.group.child {
      val m = fltk.MenuButton(0, 0, 60, 20)
      m.add("&Opt", Shortcut.None, MenuFlag.Toggle)(_ => picked :+= "opt")
      m.add("&A", Shortcut.None, MenuFlag.Radio)(_ => picked :+= "a")
      m.add("&B", Shortcut.None, MenuFlag.Radio)(_ => picked :+= "b")
      m
    }
    val red = ui.group.child {
      val f = fltk.Frame(200, 0, 40, 20)
      f.box = fltk.BoxType.FlatBox
      f.color = fltk.Color.rgb(255, 0, 0)
      f
    }
    (menu, red).tupled.use { (menu, red) =>
      def values = menu.exec(m => List("&Opt", "&A", "&B").map(p => m.findItem(p).exists(_.value)))
      for
        _  <- User.pick(menu, "&Opt")
        v1 <- values
        _  <- User.pick(menu, "&Opt") >> User.pick(menu, "&A") >> User.pick(menu, "&B")
        v2 <- values
        p  <- gui.exec(picked)
        _  <- Check(v1 == List(true, false, false) && v2 == List(false, false, true) && p == Vector("opt", "opt", "a", "b"),
                s"pick: $v1, $v2, callbacks $p")
        no <- User.pick(menu, "&Nothing").attempt
        _  <- Check(no.left.exists(_.isInstanceOf[AssertionError]), s"picking a missing item: $no")
        // The main window has a button labelled "button" too.
        _  <- User.answer(gui, "button")
        a  <- gui.choice2("Which?", "other", "button").timeout(6.seconds)
        _  <- Check(a.contains(1), s"answer pressed $a")
        // Pixels: what the frame draws.
        px <- Pixels.of(red)
        _  <- Check(px.w == 40 && px.h == 20 && px.at(5, 5) == (255, 0, 0), s"pixels: ${px.w}x${px.h}, ${px.at(5, 5)}")
        // eventually: retries failed checks until they pass, gives up after
        // `within`, and doesn't retry other errors.
        n  <- Ref[IO].of(0)
        k  <- Check.eventually(n.updateAndGet(_ + 1).flatTap(k => Check(k >= 3, s"$k")))
        late  <- Check.eventually(Check(false, "never"), 50.millis).attempt
        tries <- Ref[IO].of(0)
        other <- Check.eventually(tries.update(_ + 1) >> IO.raiseError(IllegalStateException("not a check"))).attempt
        t     <- tries.get
        _  <- Check(k == 3 && late.left.exists(_.getMessage == "never") && other.isLeft && t == 1,
                s"eventually: $k, $late, $other after $t tries")
      yield ()
    }
