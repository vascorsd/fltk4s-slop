// Regression tests for the fltk-effect layer, written for this repo. No copyright
// is claimed; CC0-1.0 (LICENSE). See docs/FP-VS-CORE.md, "Changes to fltk-effect".

package regress

import cats.effect.{IO, Ref}
import cats.syntax.all.*
import scala.concurrent.duration.*

import fltk.effect.*
import harness.Check

/** `Mvu.sync`: update and view inside the callback. After an invalid edit's
  * callback returns, the button is already inactive (the async `Mvu` leaves
  * it active for a moment: FP-VS-CORE, flight booker). A message sent by the
  * view waits for the view to end. `Cmd`s run as fibers and their messages
  * come back. A throwing update stops the loop: `failed` fails, `onError`
  * runs once, later messages are ignored. After release, `dispatch` does
  * nothing.
  */
object EffectSyncMvu extends EffectRegression:
  def name = "regress/effect_sync_mvu"

  enum Msg:
    case Edited(text: String)
    case Echo     // sent by the view, from a callback
    case Start    // starts an effect that answers Done
    case Done
    case Boom

  final case class M(text: String = "", echoes: Int = 0, started: Boolean = false, done: Boolean = false)

  def selfTest(gui: Gui, ui: Basic): IO[Unit] =
    val widgets = ui.group.child(fltk.Input(0, 0, 100, 25)).both(ui.group.child(fltk.Button(0, 30, 60, 25)))
    widgets.use { (input, echo) =>
      var depth = 0; var deepest = 0 // GUI thread: how deep views nest
      Ref[IO].of(0).flatMap { ran =>
        Ref[IO].of(0).flatMap { errors =>
          def update(m: M, msg: Msg): (M, Cmd[Msg]) = msg match
            case Msg.Edited(t) => (m.copy(text = t), Cmd.none)
            case Msg.Echo      => (m.copy(echoes = m.echoes + 1), Cmd.none)
            case Msg.Start     => (m.copy(started = true),
                                   Cmd.batch(Cmd.perform(IO.sleep(50.millis).as(Msg.Done)), Cmd.run(ran.update(_ + 1))))
            case Msg.Done      => (m.copy(done = true), Cmd.none)
            case Msg.Boom      => throw IllegalStateException("boom")
          def view(prev: Option[M], m: M): Unit =
            depth += 1; deepest = deepest.max(depth)
            ui.button.core.active = m.text.nonEmpty && m.text.forall(_.isDigit)
            // A view that calls a callback: its message must wait.
            if m.text == "echo" && !prev.exists(_.text == "echo") then echo.core.doCallback()
            depth -= 1
          Mvu.sync(gui, M(), _ => errors.update(_ + 1))(update)(view).use { mvu =>
            for
              _ <- gui.exec {
                     input.core.setCallback(i => mvu.dispatch(Msg.Edited(i.value)))
                     echo.core.setCallback(_ => mvu.dispatch(Msg.Echo))
                   }
              // The same GUI-thread call: edit, callback, and the button is
              // already right when the callback returns.
              a <- gui.exec { input.core.value = "12"; input.core.doCallback(); ui.button.core.active }
              b <- gui.exec { input.core.value = "12x"; input.core.doCallback(); ui.button.core.active }
              _ <- Check(a && !b, s"Book-like button: active after a valid edit $a, after an invalid one $b")
              // The view calls a callback: handled after the view, not inside.
              _ <- gui.exec { input.core.value = "echo"; input.core.doCallback() }
              m <- mvu.model
              d <- gui.exec(deepest)
              _ <- Check(m.echoes == 1 && d == 1, s"re-entrant message: echoes ${m.echoes}, views nested $d deep")
              // Effects: Done comes back, and the fire-and-forget one ran.
              _ <- mvu.send(Msg.Start)
              m <- Check.eventually(mvu.model.flatTap(m => Check(m.done, s"$m")), 3.seconds)
              r <- ran.get
              _ <- Check(m.started && r == 1, s"effects: $m, ran $r")
              // A throwing update stops the loop.
              n <- mvu.handled
              _ <- mvu.send(Msg.Boom)
              f <- mvu.failed.attempt.timeout(3.seconds)
              _ <- mvu.send(Msg.Edited("ignored"))
              m <- mvu.model
              e <- Check.eventually(errors.get.flatTap(e => Check(e == 1, s"onError ran $e times")), 3.seconds)
              _ <- Check(f.left.exists(_.getMessage == "boom") && m.text == "echo", s"after boom: $f, $m")
            yield ()
          } >>
            // Released: a callback that still dispatches does nothing.
            gui.exec { input.core.value = "late"; input.core.doCallback() }.attempt.flatMap { r =>
              Check(r.isRight, s"dispatch after release: $r")
            }
        }
      }
    }
