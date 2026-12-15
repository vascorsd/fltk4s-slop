package fltk

import cats.effect.{ExitCode, IO, IOApp}

/** `IOApp` for FLTK programs.
  *
  * The process' main thread becomes the GUI thread (required on macOS) and
  * runs the FLTK event loop; your program runs on the normal cats-effect
  * threads. When `run` finishes (or is cancelled, e.g. Ctrl+C), widgets are
  * released, the loop stops and the process exits.
  */
trait FltkApp extends IOApp:
  def run(gui: Gui, args: List[String]): IO[ExitCode]

  final def run(args: List[String]): IO[ExitCode] =
    Gui.resource(MainThread).use(run(_, args))

object FltkApp:
  trait Simple extends FltkApp:
    def run(gui: Gui): IO[Unit]
    final def run(gui: Gui, args: List[String]): IO[ExitCode] = run(gui).as(ExitCode.Success)
