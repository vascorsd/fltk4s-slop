// Regression tests for the fltk-effect layer, written for this repo. No copyright
// is claimed; CC0-1.0 (LICENSE). See docs/FP-VS-CORE.md, "Changes to fltk-effect".

package regress

import cats.effect.{IO, Resource}
import cats.syntax.all.*
import scala.concurrent.TimeoutException
import scala.concurrent.duration.*

import fltk.App
import fltk.effect.*
import harness.Check

/** A window with one group holding one button. */
private final case class Basic(win: Window, group: Widget[fltk.Group], button: Button)

private object Basic:
  def apply(gui: Gui, title: String): Resource[IO, Basic] =
    for
      win    <- gui.window(240, 100, title)
      group  <- win.child(fltk.Group(0, 0, 240, 100))
      button <- group.button(70, 30, 100, 40, "button")
      _      <- Resource.eval(win.show)
    yield Basic(win, group, button)

private trait EffectRegression extends harness.FpExample:
  type Ui = Basic
  def mirrors = None
  def ui(gui: Gui): Resource[IO, Basic] = Basic(gui, name)
  def awaitDone(ui: Basic): IO[Unit]    = ui.win.closeRequested

/** `events` reports the event the widget is handling, from the `handle` hook's
  * own argument. It used to report FLTK's global `Fl::event()`: the event
  * being dispatched, which isn't the one sent with `handle(e)` directly, and
  * which a nested loop run by the widget's own handling (a menu popup) has
  * changed by the time a hook that runs after it looks.
  */
object EffectEventSnapshot extends EffectRegression:
  def name = "regress/effect_event_snapshot"

  def selfTest(gui: Gui, ui: Basic): IO[Unit] =
    ui.button.subscribeEvents.use { events =>
      for
        _  <- ui.button.exec { b => b.handleEvent(Event.Enter); b.handleEvent(Event.Leave) }
        es <- events.take(2).compile.toList.timeout(3.seconds)
        _  <- Check(es.map(_.event) == List(Event.Enter, Event.Leave), s"events seen: ${es.map(_.event)}")
      yield ()
    }

/** Subscribing is a resource: once acquired, nothing is lost, even callbacks
  * fired right away (the stream versions subscribe asynchronously, when they
  * start). Each subscriber gets every callback; a snapshot function that
  * throws fails its own stream only, and isn't an FLTK callback error.
  * `gui.wrap` gives the one handle of a core widget.
  */
object EffectNoLostEvents extends EffectRegression:
  def name = "regress/effect_no_lost_events"

  def selfTest(gui: Gui, ui: Basic): IO[Unit] =
    val n = 1000
    val counted = for
      a <- ui.button.subscribeCallbacks(_ => ())
      b <- ui.button.subscribeCallbacks(_.label)
      c <- ui.button.subscribeCallbacks { _ => throw IllegalStateException("snapshot failed") }
    yield (a, b, c)
    for
      same <- gui.exec(gui.wrap(ui.button.core) eq ui.button)
      _    <- Check(same, "gui.wrap made a second handle")
      errs <- IO(App.errorCount)
      r <- counted.use { (a, b, c) =>
             ui.button.exec(btn => (1 to n).foreach(_ => btn.doCallback())) >>
               (a.take(n).compile.count, b.take(n).compile.toList, c.compile.drain.attempt).parTupled.timeout(3.seconds)
           }
      (na, labels, failed) = r
      _ <- Check(na == n, s"$na of $n callbacks")
      _ <- Check(labels.size == n && labels.forall(_ == "button"), s"${labels.size} labels")
      _ <- Check(failed.left.exists(_.getMessage == "snapshot failed"), s"throwing snapshot: $failed")
      _ <- Check(App.errorCount == errs, "a snapshot error went to App.onError")
    yield ()

/** A widget's streams end when the widget is deleted, here by FLTK (its
  * group's `clear()`), not by its resource. Subscribing afterwards gives an
  * empty stream, and using it is an error, not a crash.
  */
object EffectStreamEndsOnDelete extends EffectRegression:
  def name = "regress/effect_stream_ends_on_delete"

  def selfTest(gui: Gui, ui: Basic): IO[Unit] =
    ui.button.subscribeCallbacks(_ => ()).use { clicks =>
      for
        counting <- clicks.compile.count.start
        _        <- ui.button.click.replicateA_(3)
        _        <- ui.group.exec(_.clear())
        n        <- counting.joinWithNever.timeout(3.seconds)
        _        <- Check(n == 3, s"$n clicks")
        m        <- ui.button.clicks.compile.count.timeout(3.seconds)
        _        <- Check(m == 0, s"$m clicks after deletion")
        r        <- ui.button.setLabel("x").attempt
        _        <- Check(r.left.exists(_.isInstanceOf[fltk.WidgetDeletedException]), s"use after delete: $r")
      yield ()
    }

/** Modal dialogs can be cancelled: the dialog closes. They used to keep the
  * fiber (and so `timeout`, `interruptWhen`, Ctrl+C and the app's exit)
  * waiting until the user answered. A dialog cancelled before it showed
  * isn't shown.
  */
object EffectDialogCancel extends EffectRegression:
  def name = "regress/effect_dialog_cancel"

  private def modalShown(gui: Gui) = gui.exec(App.modal.isDefined)

  def selfTest(gui: Gui, ui: Basic): IO[Unit] =
    for
      f <- gui.message("cancel me").start
      _ <- Check.eventually(modalShown(gui).flatMap(Check(_, "no message box")))
      _ <- f.cancel.timeout(3.seconds)
      s <- modalShown(gui)
      _ <- Check(!s, "message box still shown after cancel")
      r <- gui.choice("time out?", "No", "Yes").timeout(300.millis).attempt
      _ <- Check(r.left.exists(_.isInstanceOf[TimeoutException]), s"choice: $r")
      s <- modalShown(gui)
      _ <- Check(!s, "choice still shown after its timeout")
      // Cancelled while queued behind a busy GUI thread: never shown.
      busy <- gui.exec(Thread.sleep(300)).start
      _    <- IO.sleep(50.millis)
      g    <- gui.alert("never shown").start
      _    <- IO.sleep(50.millis) >> g.cancel.timeout(3.seconds) >> busy.joinWithNever
      _    <- IO.sleep(200.millis)
      s    <- modalShown(gui)
      _    <- Check(!s, "a cancelled dialog was shown")
    yield ()

/** macOS Quit (Cmd-Q) ends an `FltkApp` the same way: FLTK sets
  * `program_should_quit` once every window accepted closing, and core's
  * loop stops on it. The flag stays set, so the effect layer's loop, which
  * restarts to serve the release, returned at once over and over (a spin
  * on the main thread) until the flag was cleared after reporting the quit.
  */
object EffectProgramShouldQuit extends EffectRegression:
  def name                  = "regress/effect_program_should_quit"
  override def endsWithQuit = true

  def selfTest(gui: Gui, ui: Basic): IO[Unit] =
    gui.exec(App.programShouldQuit(true)) >> IO.never

/** `App.quit()` from core code ends an `FltkApp` cleanly: the program is
  * cancelled and its resources are released. It used to end FLTK's loop for
  * good, so every later GUI call, including deleting the windows on release,
  * waited forever and the app never exited.
  */
object EffectAppQuit extends EffectRegression:
  def name                  = "regress/effect_app_quit"
  override def endsWithQuit = true

  def selfTest(gui: Gui, ui: Basic): IO[Unit] =
    gui.exec(App.quit()) >> IO.never
