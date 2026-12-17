// Regression tests for the fltk-effect layer, written for this repo. No copyright
// is claimed; CC0-1.0 (LICENSE). See docs/FP-VS-CORE.md, "Changes to fltk-effect".

package regress

import cats.effect.IO
import scala.concurrent.duration.*

import fltk.effect.*
import harness.Check

/** `Emitter`: values emitted by core callbacks (here a button's own core
  * callback, fired 1000 times before the stream is pulled) all arrive, in
  * order; the stream ends when the resource is released, and emitting after
  * that is a no-op. `gui.owned` closes its object on release (a TextBuffer
  * that a display used, the display deleted first).
  */
object EffectEmitter extends EffectRegression:
  def name = "regress/effect_emitter"

  def selfTest(gui: Gui, ui: Basic): IO[Unit] =
    for
      got <- Emitter[Int].use { em =>
               var n = 0 // GUI thread
               ui.button.exec { b =>
                 b.setCallback { _ => n += 1; em.emit(n) }
                 (1 to 1000).foreach(_ => b.doCallback())
               } >> em.stream.take(1000).compile.toVector.timeout(3.seconds).map(_ -> em)
             }
      (vs, em) = got
      _   <- Check(vs == (1 to 1000).toVector, s"got ${vs.size} values, first ${vs.take(3)}")
      _   <- IO(em.emit(1001))                          // released: dropped
      end <- em.stream.compile.toVector.timeout(3.seconds) // already ended
      _   <- Check(end.isEmpty, s"after release: $end")
      buf <- gui.owned(fltk.TextBuffer()).use { b =>
               ui.group.child { val d = fltk.TextDisplay(0, 0, 10, 10); d.setBuffer(b); d }.use_.as(b)
             }
      c   <- gui.exec(buf.isClosed)
      _   <- Check(c, "gui.owned didn't close the buffer")
    yield ()
