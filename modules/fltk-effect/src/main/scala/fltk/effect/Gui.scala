package fltk.effect

import cats.effect.{Deferred, IO, Resource}
import scala.collection.mutable
import scala.concurrent.ExecutionContext
import scala.concurrent.duration.*

import fltk.{App, Dialog}

/** Thrown by [[Gui.exec]] once FLTK's event loop has died (it threw), since
  * nothing would ever run the work.
  */
final class GuiStoppedException(cause: Throwable)
    extends IllegalStateException("FLTK's event loop is no longer running", cause)

/** Capability to use the GUI from cats-effect. Get one from [[FltkApp]].
  *
  * All GUI work is shifted onto the GUI thread (`evalOn`) and back, so you
  * can call everything from any fiber.
  */
final class Gui private (loopEnded: Deferred[IO, Either[Throwable, Unit]]):
  @volatile private var died: Throwable | Null = null

  // Effect wrappers by core widget, so each core widget has at most one (it
  // owns the widget's callback and handle hook). GUI thread only.
  private val wrappers = mutable.HashMap.empty[fltk.Widget, Widget[fltk.Widget]]

  /** Runs `thunk` on the GUI thread. This is the one primitive everything
    * else is built on, and the escape hatch to the whole `fltk` core API.
    * Keep it short: the UI is frozen while it runs. Not cancelable once it
    * runs (a modal call inside it runs until it returns: see [[modal]]).
    */
  def exec[A](thunk: => A): IO[A] =
    IO.defer {
      val d = died
      if d != null then IO.raiseError(GuiStoppedException(d))
      else IO(thunk).evalOn(App.executionContext)
    }

  /** The effect handle for a core widget, made once per widget. Use it on
    * widgets built with core code inside [[exec]]. GUI thread only (call it
    * inside `exec`). Not a `Resource`: the widget's owner deletes it.
    */
  def wrap[W <: fltk.Widget](w: W): Widget[W] =
    App.checkThread()
    wrappers.get(w) match
      case Some(e) => e.asInstanceOf[Widget[W]]
      case None =>
        val e = new Widget[W](this, w)
        wrappers(w) = e
        w.onDelete(() => wrappers.remove(w))
        e

  /** A top-level window, deleted (with its children) on release. */
  def window(width: Int, height: Int, title: String): Resource[IO, Window] =
    window(fltk.Window(width, height, title))

  /** A top-level window made by `create` (any window type, any position),
    * deleted (with its children) on release.
    */
  def window[W <: fltk.WindowExt](create: => W): Resource[IO, Widget[W]] =
    Resource.make(exec {
      // Unparented and closed right away (an FLTK window begins itself as the
      // current group); children are added explicitly by `child`.
      val w = fltk.Group.unparented(create)
      w.end()
      wrap(w)
    })(_.delete)

  def setScheme(scheme: fltk.Scheme): IO[Unit] = exec(App.setScheme(scheme))

  /** Completes when FLTK's loop was told to quit (`App.quit()`, from any
    * code, or the macOS Quit menu). [[FltkApp]] then cancels the program, so its resources are
    * released while the loop still runs.
    */
  def quitRequested: IO[Unit] = loopEnded.get.flatMap(IO.fromEither)

  // ------------------------------------------------------------- dialogs ----
  // A modal dialog runs a nested event loop on the GUI thread; the rest of
  // the app (other fibers, GUI work they queue) keeps going meanwhile.

  def message(text: String): IO[Unit] = modal(Dialog.message(text))
  def alert(text: String): IO[Unit]   = modal(Dialog.alert(text))
  /** The index of the button clicked; closing the dialog counts as 0. */
  def choice(text: String, button0: String, button1: String, button2: String = ""): IO[Int] =
    modal(Dialog.choice(text, button0, button1, button2))
  /** Like [[choice]], but closing the dialog (Esc, its close button) gives
    * None, so it's never taken for an answer.
    */
  def choice2(text: String, button0: String, button1: String, button2: String = ""): IO[Option[Int]] =
    modal(Dialog.choice2(text, button0, button1, button2))
  def prompt(text: String, default: String = ""): IO[Option[String]] =
    modal(Dialog.input(text, default))

  /** Runs a blocking modal call (a dialog, `Dialog.colorChooser`, a popup
    * menu...) on the GUI thread, cancelably: cancelling the fiber hides the
    * top modal window until the call returns (or skips it if it didn't start).
    * With nested modal calls that hides the innermost one.
    */
  def modal[A](show: => A): IO[A] =
    IO.uncancelable { poll =>
      // GUI-thread state of this one call.
      var state = 0 // 0 not started, 1 running, 2 done, 3 cancelled before start
      val run = exec {
        if state == 3 then None
        else
          state = 1
          try Some(show)
          finally state = 2
      }
      run.start.flatMap { f =>
        val stop =
          (exec {
            state match
              case 0 => state = 3
              case 1 => App.modal.foreach(_.hide())
              case _ => ()
          } >> IO.sleep(50.millis)).foreverM
        // None only comes from `stop`, i.e. after this fiber was cancelled.
        poll(f.joinWithNever)
          .flatMap(r => IO.fromOption(r)(IllegalStateException("modal call skipped")))
          .onCancel(stop.race(f.join).void)
      }
    }

object Gui:
  /** Runs the FLTK event loop on `mainThread` while the resource is in use.
    *
    * The loop outlives `App.quit()` and macOS Quit (Cmd-Q): it reports the
    * quit ([[Gui.quitRequested]]) and starts again, so releasing widgets
    * afterwards still works. It stops for good when the resource is released.
    *
    * Cmd-Q sets FLTK's `program_should_quit` flag, which stays set and makes
    * `runUntilQuit` return at once. Once the quit is reported the flag is
    * cleared, or the restarted loop would spin until the release.
    */
  private[effect] def resource(mainThread: ExecutionContext): Resource[IO, Gui] =
    Resource.eval(Deferred[IO, Either[Throwable, Unit]]).flatMap { ended =>
      val gui = new Gui(ended)
      val releasing = java.util.concurrent.atomic.AtomicBoolean(false)
      val once: IO[Unit] = IO {
        App.runUntilQuit()
        if App.shouldProgramQuit then App.programShouldQuit(false) // reported below
      }.evalOn(mainThread)
      lazy val loop: IO[Unit] =
        once.attempt.flatMap {
          case Left(e) =>
            gui.died = e
            ended.complete(Left(e)).void
          case Right(_) =>
            if releasing.get then IO.unit else ended.complete(Right(())) >> loop
        }
      Resource
        .make(loop.start) { fiber =>
          IO { releasing.set(true); App.quit() } >> fiber.join.void
        }
        .map(_ => gui)
    }
