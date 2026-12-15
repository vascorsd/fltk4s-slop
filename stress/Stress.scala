import cats.effect.{IO, Ref}
import cats.syntax.all.*
import scala.concurrent.duration.*
import scala.scalanative.unsafe.*

import fltk.*
import fltk.sys.fl

/** Threading/GC torture test for the fltk <-> cats-effect bridge.
  *
  * Run (opens a small window for ~8s, then exits on its own):
  *   SCALANATIVE_MAX_HEAP_SIZE=32m scala-cli run src stress --main-class Stress
  *
  * At the same time:
  *  - 4 fibers allocate garbage nonstop on cats-effect worker threads
  *    (forces frequent stop-the-world GCs);
  *  - an FLTK timer calls back into Scala every 1ms from INSIDE Fl_wait()
  *    (a @blocking extern), allocating there too;
  *  - one fiber hammers GUI round-trips (evalOn GUI thread + button callbacks).
  * A hang = GC waiting on the GUI thread (missing @blocking); a crash = bad
  * GC state handling in C -> Scala callbacks.
  */
object Stress extends FltkApp.Simple:
  @volatile var timerHits = 0L
  @volatile var sink: AnyRef = null

  val tick: CFuncPtr1[Ptr[Byte], Unit] = CFuncPtr1.fromScalaFunction { (_: Ptr[Byte]) =>
    timerHits += 1
    sink = List.fill(200)(new Array[Byte](64))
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
        _      <- btn.onClick(clicks.update(_ + 1))
        _      <- win.show
        allocs <- Ref[IO].of(0L)
        garbage = (IO(List.fill(5000)(new Array[Byte](256)).size) >> allocs.update(_ + 1)).foreverM
        hammer  = (btn.click >> win.setLabel("stress") >> trips.update(_ + 1)).foreverM

        // Phase 1: GUI idle (main thread parked in Fl_wait), workers make garbage.
        _      <- IO.println("phase 1: idle GUI + GC pressure (4s)")
        _      <- List.fill(4)(garbage).parSequence_.timeoutTo(4.seconds, IO.unit)
        a      <- allocs.get
        _      <- IO.println(s"  ok: $a garbage batches")

        // Phase 2: everything at once.
        _      <- IO.println("phase 2: + 1ms C timer callbacks + GUI round-trips (8s)")
        _      <- gui.exec(fl.Fl_add_timeout(0.001, tick, null))
        _      <- (List.fill(4)(garbage) :+ hammer).parSequence_.timeoutTo(8.seconds, IO.unit)
        _      <- gui.exec(fl.Fl_remove_timeout(tick, null))
        c      <- clicks.get
        t      <- trips.get
        _      <- IO.println(s"  ok: timer callbacks=$timerHits, gui round-trips=$t, click handlers=$c")
      yield ()
    }
