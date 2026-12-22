import cats.effect.{ExitCode, IO, Ref}
import cats.syntax.all.*
import scala.concurrent.duration.*
import scala.scalanative.unsafe.*

import fltk.effect.*
import fltk.sys.fl

/** Threading/GC torture test for the whole stack. Opens a small window for
  * ~15s, then exits on its own with a report.
  *
  *   SCALANATIVE_MAX_HEAP_SIZE=32m sbt stress/run
  *
  * Phase 1: GUI idle (main thread asleep in Fl_wait) while workers make
  *          garbage. Hangs forever if Fl_wait isn't `@blocking`.
  * Phase 2: + an FLTK timer calling into Scala every 1ms from inside Fl_wait,
  *          + nonstop GUI round-trips and click events through fs2.
  * Phase 3: a nested event loop (what a modal dialog does) running on the GUI
  *          thread; queued GUI work must keep flowing meanwhile.
  *
  * Each phase checks that its work actually happened (timer hits, clicks,
  * round-trips > 0) and has a watchdog: a phase that hangs fails the run. Prints
  * `stress: PASS` and exits 0, or `stress: FAIL ...` and exits 1.
  */
object Stress extends FltkApp:
  @volatile var timerHits    = 0L
  @volatile var sink: AnyRef = null

  val tick: CFuncPtr1[Ptr[Byte], Unit] = CFuncPtr1.fromScalaFunction { (_: Ptr[Byte]) =>
    Stress.timerHits += 1
    Stress.sink = List.fill(200)(new Array[Byte](64))
    fl.Fl_repeat_timeout(0.001, Stress.tick, null)
  }

  private def check(cond: Boolean, msg: => String): IO[Unit] = IO.raiseUnless(cond)(AssertionError(msg))

  /** Runs `io`, a phase; if it hasn't ended after `limit`, fails the run at
    * once. (Not by cancelling it: a phase hung in a GUI call can't be
    * cancelled, and releasing the window would hang on the same GUI thread.)
    */
  private def watchdog[A](name: String, limit: FiniteDuration)(io: IO[A]): IO[A] =
    io.start.flatMap { f =>
      IO.race(f.joinWithNever, IO.sleep(limit)).flatMap {
        case Left(a)  => IO.pure(a)
        case Right(_) =>
          IO.consoleForIO.errorln(s"stress: FAIL: $name hung (still running after $limit)") >> IO(scala.sys.exit(1))
      }
    }

  def run(gui: Gui, args: List[String]): IO[ExitCode] =
    val ui = for
      win <- gui.window(300, 80, "stress")
      btn <- win.button(10, 10, 120, 40, "button")
    yield (win, btn)

    ui.use { (win, btn) =>
      for
        clicks <- Ref[IO].of(0L)
        trips  <- Ref[IO].of(0L)
        allocs <- Ref[IO].of(0L)
        _      <- win.show
        garbage     = (IO(List.fill(5000)(new Array[Byte](256)).size) >> allocs.update(_ + 1)).foreverM
        roundTrips  = (btn.click >> win.setLabel("stress") >> trips.update(_ + 1)).foreverM
        countClicks = btn.clicks.foreach(_ => clicks.update(_ + 1)).compile.drain

        _ <- IO.println("phase 1: idle GUI + GC pressure (4s)")
        _ <- watchdog("phase 1", 15.seconds)(List.fill(4)(garbage).parSequence_.timeoutTo(4.seconds, IO.unit))
        a <- allocs.get
        _ <- check(a > 0, "phase 1: no garbage batch finished")
        _ <- IO.println(s"  ok: $a garbage batches")

        _ <- IO.println("phase 2: + 1ms C timer callbacks + GUI round-trips + click stream (8s)")
        _ <- watchdog("phase 2", 20.seconds) {
               gui.exec(fl.Fl_add_timeout(0.001, tick, null)) >>
                 (List.fill(4)(garbage) :+ roundTrips :+ countClicks).parSequence_.timeoutTo(8.seconds, IO.unit) >>
                 gui.exec(fl.Fl_remove_timeout(tick, null))
             }
        c <- clicks.get
        t <- trips.get
        _ <- check(timerHits > 0 && t > 0 && c > 0, s"phase 2: timer callbacks=$timerHits, round-trips=$t, clicks=$c (all must be > 0)")
        _ <- IO.println(s"  ok: timer callbacks=$timerHits, gui round-trips=$t, clicks seen by stream=$c")

        _  <- IO.println("phase 3: nested event loop on the GUI thread for 2s (like a modal dialog)")
        t0 <- trips.get
        nested = gui.exec {
                   val end = System.nanoTime() + 2.seconds.toNanos
                   // only wake-ups end these waits early; the last one ends at
                   // `end` (the round trips stop then, and nothing would wake it)
                   while System.nanoTime() < end do fl.Fl_wait_for((end - System.nanoTime()) / 1e9)
                 }
        s3 <- IO.monotonic
        _  <- watchdog("phase 3", 15.seconds)(nested.both(roundTrips.timeoutTo(2.seconds, IO.unit)))
        e3 <- IO.monotonic
        t1 <- trips.get
        _  <- check(t1 > t0, "phase 3: no GUI round-trip while the nested loop ran")
        _  <- IO.println(s"  ok: ${t1 - t0} gui round-trips while the nested loop ran (phase took ${(e3 - s3).toMillis}ms)")
        _  <- check(fltk.App.errorCount == 0, s"${fltk.App.errorCount} exception(s) in FLTK callbacks")
      yield ()
    }.attempt.flatMap {
      case Right(_) => IO.println("stress: PASS").as(ExitCode.Success)
      case Left(e)  => IO.consoleForIO.errorln(s"stress: FAIL: ${e.getMessage}").as(ExitCode.Error)
    }
