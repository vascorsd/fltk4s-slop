// Ported from FLTK `test/adjuster.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/adjuster.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/Adjuster.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}

import fltk.effect.*
import harness.{Check, Logic}

/** FLTK test/adjuster.cxx: two `Fl_Adjuster`s (one wide, one tall), each
  * showing its formatted value in a box next to it. Each adjuster's values
  * (formatted in the callback's snapshot) stream into its box's label.
  */
object Adjuster extends harness.FpExample:
  def name    = "fltktest/adjuster"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/Adjuster.scala")

  final case class Ui(window: Widget[fltk.DoubleWindow], b1: Frame, a1: Widget[fltk.Adjuster], b2: Frame, a2: Widget[fltk.Adjuster], logic: IO[Nothing])

  private def box(x: Int, y: Int) =
    val b = fltk.Frame(x, y, 80, 25)
    b.box = BoxType.DownBox
    b.color = Color.White
    b

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      window <- gui.window(fltk.DoubleWindow(320, 100, "adjuster")) // argv[0]
      b1     <- window.child(box(20, 30))
      a1     <- window.child(fltk.Adjuster(20 + 80, 30, 3 * 25, 25))
      b2     <- window.child(box(20 + 80 + 4 * 25, 30))
      a2     <- window.child(fltk.Adjuster(20 + 80 + 4 * 25 + 80, 10, 25, 3 * 25))
      // the boxes start with the adjusters' formatted values (core: adjcb() once)
      _      <- Resource.eval(gui.exec { b1.core.label = a1.core.format; b2.core.label = a2.core.format })
      v1     <- a1.subscribeCallbacks(_.format) // FLTK formats into the box's label buffer
      v2     <- a2.subscribeCallbacks(_.format)
      logic  <- Logic(v1.through(b1.labels).merge(v2.through(b2.labels)).compile.drain)
      _      <- Resource.eval(window.exec(w => w.resizable(w)) >> window.show)
    yield Ui(window, b1, a1, b2, a2, logic)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.window.closeRequested, ui.logic).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      s <- gui.exec((a1.core.w > a1.core.h, a2.core.h > a2.core.w))
      _ <- Check(s == (true, true), "one wide and one tall adjuster")
      before <- gui.exec((b1.core.label, a1.core.format))
      _ <- Check(before._1 == before._2 && before._1.toDoubleOption.contains(0.0), s"initial label '${before._1}'")
      _ <- a1.exec { a => a.value = 2.5; a.doCallback() }
      _ <- Check.eventually(gui.exec((b1.core.label, a1.core.format)).flatMap((l, f) =>
             Check(l == f && l.toDoubleOption.contains(2.5), s"label after change: '$l'")))
      s <- gui.exec((b2.core.label, a2.core.format, b1.core.label))
      _ <- Check(s._1 == s._2 && s._1 != s._3, "the other box is independent")
    yield ()
