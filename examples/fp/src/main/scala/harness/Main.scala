package harness

import cats.effect.{ExitCode, IO}
import scala.concurrent.duration.*

import fltk.App
import fltk.effect.*

/** Runs an fp example by name.
  *
  *   fp --list                 all example names
  *   fp sevenguis/counter      run one (a unique suffix like `counter` is ambiguous
  *                             here: rs/counter and sevenguis/counter)
  *
  * Smoke mode, used by examples/fp/smoke.sh: with FLTK_SMOKE=<seconds> the
  * example's UI is built, `selfTest` runs once it's up, the windows stay
  * until <seconds> have passed, then everything is released. Prints
  * `SMOKE OK <name>` and exits 0 only if the test passed, nothing threw (in
  * FLTK callbacks too: App.errorCount; in background logic too, even after
  * the test's last check: BackgroundErrors) and every widget was deleted.
  */
object Main extends FltkApp:
  /** Every `object X extends FpExample`, collected by build.sbt. */
  val all: List[FpExample] = FpExamples.all.sortBy(_.name)

  def run(gui: Gui, args: List[String]): IO[ExitCode] =
    args match
      case Nil | List("--list") => IO(all.foreach(e => println(e.name))).as(ExitCode.Success)
      case List("--soak")       => FpSoak.run(gui)
      case List(name) =>
        find(name) match
          case Left(err) => IO.println(err).as(ExitCode(2))
          case Right(ex) =>
            scala.sys.env.get("FLTK_SMOKE").flatMap(_.toDoubleOption) match
              case None       => ex.ui(gui).use(ex.awaitDone).as(ExitCode.Success)
              case Some(secs) => smoke(gui, ex, secs)
      case _ => IO.println("usage: fp [--list | --soak | <example>]").as(ExitCode(2))

  private def find(name: String): Either[String, FpExample] =
    val q = name.toLowerCase
    all.find(_.name == q).map(Right(_)).getOrElse {
      all.filter(_.name.endsWith("/" + q)) match
        case List(one) => Right(one)
        case Nil       => Left(s"no example '$name' (see --list)")
        case many      => Left(s"ambiguous: ${many.map(_.name).mkString(", ")}")
    }

  private def smoke(gui: Gui, ex: FpExample, secs: Double): IO[ExitCode] =
    val total = (secs * 1000).toLong.millis
    // Every widget the example made is deleted when its resource is released.
    val leftOver = gui.exec(fltk.Widget.liveCount).flatMap { n =>
      Check(n == 0, s"$n widget(s) still alive after the UI was released")
    } >> gui.exec(App.shouldProgramQuit).flatMap { set =>
      // A reported macOS Quit must not stay set: the event loop would spin.
      Check(!set, "FLTK's program_should_quit flag is still set after the quit was reported")
    }
    val run =
      IO.monotonic.flatMap { start =>
        ex.ui(gui).use { ui =>
          IO.sleep((total / 2).min(300.millis)) >>
            ex.selfTest(gui, ui) >>
            IO.monotonic.flatMap(now => IO.sleep((start + total - now).max(Duration.Zero))) >>
            // FLTK_SCREENSHOTS=<dir>: save the windows, like the core harness
            // does, so fp-compare.sh can compare them with the core version's
            scala.sys.env.get("FLTK_SCREENSHOTS").filter(_.nonEmpty).fold(IO.unit) { dir =>
              gui.exec(Screenshots.capture(dir, ex.name)).void
            }
        }
      } >> leftOver
    def report(result: Either[Throwable, Unit]): IO[ExitCode] = BackgroundErrors.all.flatMap { bg =>
      // Background errors the self-test didn't already fail with
      val unseen = bg.filterNot(e => result.left.toOption.exists(_ eq e))
      val problems = List(
        result.left.toOption.map(e => s"failed: $e"),
        Option.when(unseen.nonEmpty)(s"background logic failed: ${unseen.mkString(", ")}"),
        Option.when(App.errorCount > 0)(s"${App.errorCount} exception(s) in callbacks (printed above)")
      ).flatten
      result.left.foreach(_.printStackTrace())
      unseen.foreach(_.printStackTrace())
      if problems.isEmpty then IO.println(s"SMOKE OK ${ex.name}").as(ExitCode.Success)
      else IO.consoleForIO.errorln(s"SMOKE FAIL ${ex.name}: ${problems.mkString("; ")}").as(ExitCode.Error)
    }
    // `App.quit()` makes FltkApp cancel this. Releasing the UI still needs
    // the event loop: if it didn't run, this would hang (and smoke.sh's
    // alarm would fail it).
    val quitByApp =
      if ex.endsWithQuit then leftOver.timeout(10.seconds).attempt.flatMap(report).void
      else IO.consoleForIO.errorln(s"SMOKE FAIL ${ex.name}: cancelled (App.quit?)")
    run.timeout(60.seconds).attempt.flatMap { r =>
      if ex.endsWithQuit then report(r.flatMap(_ => Left(AssertionError("App.quit() didn't end the program"))))
      else report(r)
    }.onCancel(quitByApp)
