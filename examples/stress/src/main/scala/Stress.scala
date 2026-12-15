import cats.effect.{IO, Ref}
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
  */
object Stress extends FltkApp.Simple:
  @volatile var timerHits    = 0L
  @volatile var sink: AnyRef = null

  val tick: CFuncPtr1[Ptr[Byte], Unit] = CFuncPtr1.fromScalaFunction { (_: Ptr[Byte]) =>
    Stress.timerHits += 1
    Stress.sink = List.fill(200)(new Array[Byte](64))
    fl.Fl_repeat_timeout(0.001, Stress.tick, null)
  }

  def run(gui: Gui): IO[Unit] =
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
        _ <- List.fill(4)(garbage).parSequence_.timeoutTo(4.seconds, IO.unit)
        a <- allocs.get
        _ <- IO.println(s"  ok: $a garbage batches")

        _ <- IO.println("phase 2: + 1ms C timer callbacks + GUI round-trips + click stream (8s)")
        _ <- gui.exec(fl.Fl_add_timeout(0.001, tick, null))
        _ <- (List.fill(4)(garbage) :+ roundTrips :+ countClicks).parSequence_.timeoutTo(8.seconds, IO.unit)
        _ <- gui.exec(fl.Fl_remove_timeout(tick, null))
        c <- clicks.get
        t <- trips.get
        _ <- IO.println(s"  ok: timer callbacks=$timerHits, gui round-trips=$t, clicks seen by stream=$c")

        _  <- IO.println("phase 3: nested event loop on the GUI thread for 2s (like a modal dialog)")
        t0 <- trips.get
        nested = gui.exec {
                   val end = System.nanoTime() + 2.seconds.toNanos
                   while System.nanoTime() < end do fl.Fl_wait_for(10.0) // only wake-ups end these waits early
                 }
        s3 <- IO.monotonic
        _  <- nested.both(roundTrips.timeoutTo(2.seconds, IO.unit))
        e3 <- IO.monotonic
        t1 <- trips.get
        _  <- IO.println(s"  ok: ${t1 - t0} gui round-trips while the nested loop ran (phase took ${(e3 - s3).toMillis}ms)")
      yield ()
    }
