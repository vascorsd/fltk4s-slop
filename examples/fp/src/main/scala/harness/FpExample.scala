package harness

import cats.effect.{IO, Resource}
import scala.concurrent.duration.*

import fltk.effect.*

/** An fp-style port of a core-style example in `examples/upstream`: same UI,
  * same behaviour, same self-checks, written with IO / Resource / fs2 over
  * `fltk-effect`.
  */
trait FpExample:
  /** Its name; the same as the core example's in `upstream --list`. */
  def name: String

  /** The core-style example this one mirrors (its source file); None for
    * the regression tests of the effect layer.
    */
  def mirrors: Option[String]

  /** The self-test ends the app with core's `App.quit()` (smoke mode then
    * checks that everything was released anyway).
    */
  def endsWithQuit: Boolean = false

  type Ui

  /** Builds the UI and starts its logic. Both live while the resource is in
    * use; releasing it stops the logic and deletes the windows.
    */
  def ui(gui: Gui): Resource[IO, Ui]

  /** Runs until the user is done, usually until the main window is closed
    * (the core version: until `App.run()` returns).
    */
  def awaitDone(ui: Ui): IO[Unit]

  /** Run by the smoke test once the UI is up: drive the UI programmatically
    * and fail if the result is wrong.
    */
  def selfTest(gui: Gui, ui: Ui): IO[Unit]

/** Assertions for self-tests. */
object Check:
  def apply(cond: Boolean, msg: => String = "check failed"): IO[Unit] =
    IO.raiseUnless(cond)(AssertionError(msg))

  /** Retries `check` until it passes (GUI updates arrive asynchronously). */
  def eventually[A](check: IO[A], within: FiniteDuration = 10.seconds): IO[A] =
    def go(deadline: FiniteDuration): IO[A] =
      check.handleErrorWith {
        case e: AssertionError =>
          IO.monotonic.flatMap(now => if now > deadline then IO.raiseError(e) else IO.sleep(10.millis) >> go(deadline))
        case e => IO.raiseError(e)
      }
    IO.monotonic.flatMap(now => go(now + within))

/** Errors of background logic ([[Logic]], [[Loop]], so [[Mvu]] too), kept for
  * the smoke report. An example races its logic with what it waits for, but an
  * error after the self-test's last await, or in an example whose self-test
  * never awaits the logic, would otherwise be dropped when the UI is released
  * and the run would pass. Thread-safe.
  */
object BackgroundErrors:
  private val errors = cats.effect.Ref.unsafe[IO, List[Throwable]](Nil)

  /** Records `e`. */
  def record(e: Throwable): IO[Unit] = errors.update(e :: _)

  /** Records `e` and fails with it again. */
  def recordAndRethrow[A](e: Throwable): IO[A] = record(e) >> IO.raiseError(e)

  /** Every error recorded so far, oldest first. */
  def all: IO[List[Throwable]] = errors.get.map(_.reverse)

/** Program logic running in the background of a UI. */
object Logic:
  /** Starts `io` for the life of the resource. The `IO` it gives fails with
    * `io`'s error if `io` fails, and never completes otherwise: race it with
    * whatever the program waits for, so errors aren't lost. (In smoke mode
    * the error is also recorded in [[BackgroundErrors]], which fails the run.)
    */
  def apply(io: IO[Unit]): Resource[IO, IO[Nothing]] =
    io.handleErrorWith(e => BackgroundErrors.recordAndRethrow(e)).background.map(_.flatMap {
      case cats.effect.Outcome.Errored(e) => IO.raiseError(e)
      case _                              => IO.never
    })
