package fltk

import cats.effect.{Deferred, IO, Outcome, Resource}
import cats.effect.std.Dispatcher
import scala.concurrent.ExecutionContext
import scala.scalanative.unsafe.*

import fltk.sys.fl
import fltk.sys.window.*

enum Scheme(private[fltk] val name: String):
  case Base    extends Scheme("base")
  case Gtk     extends Scheme("gtk+")
  case Gleam   extends Scheme("gleam")
  case Plastic extends Scheme("plastic")
  case Oxy     extends Scheme("oxy")

/** Capability to do GUI work. You get one from [[FltkApp]].
  *
  * Every method returns an `IO` that, when run, hops onto the GUI thread,
  * does the FLTK call, and hops back. So you can use widgets from any fiber.
  */
final class Gui private (loop: GuiLoop, dispatcher: Dispatcher[IO]):

  /** Escape hatch: run raw `fltk.sys` calls on the GUI thread. Keep it short,
    * since the whole UI is frozen while it runs.
    */
  def exec[A](thunk: => A): IO[A] = IO(thunk).evalOn(loop)

  /** Called by the callback trampoline (on the GUI thread): start the handler
    * as a new fiber and return immediately. Errors are reported, not fatal.
    */
  private[fltk] def fire(handler: IO[Unit]): Unit =
    dispatcher.unsafeRunAndForget(handler.handleErrorWith(e => IO(e.printStackTrace())))

  def setScheme(scheme: Scheme): IO[Unit] =
    exec(Zone(fl.Fl_set_scheme(toCString(scheme.name)))).void

  /** A top-level window. The OS picks its position. It's deleted (with all
    * its children) when the resource is released.
    */
  def window(width: Int, height: Int, title: String): Resource[IO, Window] =
    Resource.eval(Deferred[IO, Unit]).flatMap { closeRequested =>
      Resource.make(exec {
        val id  = Callbacks.newId()
        val ptr = Fl_Window_new_wh(width, height, null)
        // FLTK's constructor makes the window the implicit "current group",
        // so new widgets get added to it. We close that right away and add
        // children explicitly instead (no hidden global state).
        Fl_Window_end(ptr)
        val w = Window(this, id, ptr, closeRequested)
        w.setup(title)
        Callbacks.set(id, () => fire(closeRequested.complete(()).void))
        w
      })(_.destroy)
    }

object Gui:
  /** Starts the FLTK loop on `mainThread` and stops it on release. */
  private[fltk] def resource(mainThread: ExecutionContext): Resource[IO, Gui] =
    val eventLoop = Resource.make(
      IO(GuiLoop()).flatMap(loop => IO(loop.run()).evalOn(mainThread).start.map(loop -> _))
    ) { (loop, fiber) =>
      IO(loop.stop()) >> fiber.join.flatMap {
        case Outcome.Errored(e) => IO.raiseError(e)
        case _                  => IO.unit
      }
    }

    for
      (loop, _)  <- eventLoop
      dispatcher <- Dispatcher.parallel[IO](await = false) // released first: cancels running handlers
    yield Gui(loop, dispatcher)
