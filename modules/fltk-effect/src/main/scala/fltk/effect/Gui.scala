package fltk.effect

import cats.effect.{IO, Outcome, Resource}
import scala.concurrent.ExecutionContext

import fltk.{App, Dialog}

/** Capability to use the GUI from cats-effect. Get one from [[FltkApp]].
  *
  * All GUI work is shifted onto the GUI thread (`evalOn`) and back, so you
  * can call everything from any fiber.
  */
final class Gui private ():

  /** Runs `thunk` on the GUI thread. This is the one primitive everything
    * else is built on, and the escape hatch to the whole `fltk` core API.
    * Keep it short: the UI is frozen while it runs.
    */
  def exec[A](thunk: => A): IO[A] = IO(thunk).evalOn(App.executionContext)

  /** A top-level window, deleted (with its children) on release. */
  def window(width: Int, height: Int, title: String): Resource[IO, Window] =
    Resource.make(exec {
      // Unparented and closed right away (an FLTK window begins itself as the
      // current group); children are added explicitly by the Group resources.
      val w = fltk.Group.unparented(fltk.Window(width, height, title))
      w.end()
      Window(this, w)
    })(_.delete)

  def setScheme(scheme: fltk.Scheme): IO[Unit] = exec(App.setScheme(scheme))

  // Modal dialogs: the fiber waits for the answer, the rest of the app
  // (other fibers, UI updates) keeps going.
  def message(text: String): IO[Unit] = exec(Dialog.message(text))
  def alert(text: String): IO[Unit]   = exec(Dialog.alert(text))
  def choice(text: String, button0: String, button1: String, button2: String = ""): IO[Int] =
    exec(Dialog.choice(text, button0, button1, button2))
  def prompt(text: String, default: String = ""): IO[Option[String]] =
    exec(Dialog.input(text, default))

object Gui:
  /** Runs the FLTK event loop on `mainThread` while the resource is in use. */
  private[effect] def resource(mainThread: ExecutionContext): Resource[IO, Gui] =
    Resource
      .make(IO(App.runUntilQuit()).evalOn(mainThread).start) { loop =>
        IO(App.quit()) >> loop.join.flatMap {
          case Outcome.Errored(e) => IO.raiseError(e)
          case _                  => IO.unit
        }
      }
      .map(_ => new Gui())
