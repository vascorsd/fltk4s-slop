package fltk.effect

import cats.effect.{ExitCode, IO, IOApp, Outcome}

/** `IOApp` for FLTK programs.
  *
  * The main thread becomes the GUI thread and runs FLTK's event loop (macOS
  * requires that); your program runs on the normal cats-effect threads. When
  * `run` finishes or is cancelled (Ctrl+C), widgets are released, the loop
  * stops and the process exits.
  *
  * `App.quit()` (from anywhere, e.g. a "Quit" menu item written in core
  * style) cancels `run`, its resources are released, and the app exits with
  * success. If the event loop itself fails, the app fails with its error
  * right away (`run` can't be released then: that needs the loop).
  */
trait FltkApp extends IOApp:
  def run(gui: Gui, args: List[String]): IO[ExitCode]

  final def run(args: List[String]): IO[ExitCode] =
    Gui.resource(MainThread).use { gui =>
      run(gui, args).start.flatMap { program =>
        IO.race(program.join, gui.quitRequested.attempt).flatMap {
          case Left(Outcome.Succeeded(code)) => code
          case Left(Outcome.Errored(e))      => IO.raiseError(e)
          case Left(Outcome.Canceled())      => IO.canceled >> IO.never
          case Right(Right(()))              => program.cancel.as(ExitCode.Success)
          case Right(Left(e))                => IO.raiseError(e)
        }.onCancel(program.cancel)
      }
    }

object FltkApp:
  trait Simple extends FltkApp:
    def run(gui: Gui): IO[Unit]
    final def run(gui: Gui, args: List[String]): IO[ExitCode] = run(gui).as(ExitCode.Success)
