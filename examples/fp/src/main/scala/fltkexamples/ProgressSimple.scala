// Ported from FLTK `examples/progress-simple.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/progress-simple.cxx
//   Copyright 2005,2012 Greg Ercolano. Copyright 1998-2017 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltkexamples/ProgressSimple.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltkexamples

import cats.effect.{IO, Resource}
import cats.syntax.all.*
import scala.concurrent.duration.*

import fltk.effect.*
import harness.{Check, Loop}

/** FLTK examples/progress-simple.cxx: pressing the button runs a "long
  * computation" while a progress bar, added to the window for the duration,
  * counts to 100%; then the bar is removed and deleted.
  *
  * The computation is a [[Loop]] step: the bar is a resource used for the
  * duration of the step, and each of the 500 steps updates it with one GUI
  * hop. The UI stays alive without the original's `Fl::check()` calls: the
  * computation isn't on the GUI thread. What the run saw is the loop's
  * state, for the test.
  */
object ProgressSimple extends harness.FpExample:
  def name    = "fltkexamples/progress_simple"
  def mirrors = Some("examples/upstream/src/main/scala/fltkexamples/ProgressSimple.scala")

  /** What the last run saw: the button's state and the window's children
    * during it, and the bar's labels and values.
    */
  final case class Run(buttonActive: Boolean, barChildren: Int, labels: Vector[String], values: Vector[Double])

  final case class Ui(win: Window, butt: Button, loop: Loop[Option[Run]])

  private def bar: fltk.Progress =
    val progress = fltk.Progress(10, 50, 200, 30)
    progress.minimum = 0                        // set progress range to be 0.0 ~ 1.0
    progress.maximum = 1
    progress.color = Color(0x88888800)          // background color
    progress.selectionColor = Color(0x4444ff00) // progress bar color
    progress.labelColor = Color.White           // percent text color
    progress

  def ui(gui: Gui): Resource[IO, Ui] =
    def compute(win: Window, butt: Button): IO[Run] =
      butt.exec(_.deactivate()) >>                    // prevent button from being pressed again
        win.child(bar).use { progress =>               // add progress bar to the window, for the run
          for
            seen  <- gui.exec((butt.core.active, win.core.childCount))
            steps <- (1 to 500).toVector.traverse { t =>
                       progress.exec { p =>
                         p.value = t / 500.0             // update progress bar with 0.0 ~ 1.0 value
                         p.label = s"${((t / 500.0) * 100.0).toInt}%" // update progress bar's label
                         (p.label, p.value)
                       } <* IO.sleep(1.millis)           // 'your stuff' that's compute intensive
                     }
          yield Run(seen._1, seen._2, steps.map(_._1), steps.map(_._2))
        }.guarantee(butt.exec(_.activate()) >> win.redraw) // the bar is gone: reactivate the button (even after an error), redraw
    for
      win  <- gui.window(220, 90, "")
      butt <- win.button(10, 10, 100, 25, "Press")
      _    <- Resource.eval(win.exec(w => w.resizable(w)) >> win.show)
      pres <- butt.subscribeCallbacks(_ => ())
      loop <- Loop(Option.empty[Run], pres)((_, _) => compute(win, butt).map(Some(_)))
    yield Ui(win, butt, loop)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.loop.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      r <- loop.after(butt.click).map(_.get)
      _ <- Check(!r.buttonActive && r.barChildren == 2, s"during the loop: button active ${r.buttonActive}, children ${r.barChildren}")
      _ <- Check(r.labels.size == 500 && r.labels.head == "0%" && r.labels(249) == "50%" && r.labels.last == "100%",
             s"labels ${r.labels.take(3)} .. ${r.labels.last}")
      _ <- Check(r.values.zip(r.values.tail).forall(_ < _) && r.values.last == 1.0, s"values not increasing to 1: ${r.values.last}")
      a <- gui.exec((butt.core.active, win.core.childCount))
      _ <- Check(a._1 && a._2 == 1, s"after: button active ${a._1}, children ${a._2}")
    yield ()
