// Ported from FLTK `test/grid_buttons.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/grid_buttons.cxx
//   Copyright 2021 by Albrecht Schlosser
//   Copyright 2022-2023 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/GridButtons.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}
import cats.syntax.all.*

import fltk.effect.*
import harness.Check

/** FLTK test/grid_buttons.cxx: a row of five buttons spaced out with an
  * `Fl_Grid` ([New] [Options] <gap> [About] [Help] <gap> [Quit]): only the
  * two empty columns grow when the window is resized. No program logic:
  * widgets are resources.
  */
object GridButtons extends harness.FpExample:
  def name    = "fltktest/grid_buttons"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/GridButtons.scala")

  // Q: How to achieve a spaced out layout?
  // https://groups.google.com/g/fltkgeneral/c/haet7hOQR0g
  // A: We use an Fl_Grid with 1 x 7 cells (5 buttons) as requested:
  // [New] [Options] <gap> [About] [Help] <gap> [Quit]

  final case class Ui(win: Widget[fltk.DoubleWindow], grid: Widget[fltk.Grid], bs: Seq[Button])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      win  <- gui.window(fltk.DoubleWindow(460, 200, "Fl_Grid Row with 5 Buttons"))
      grid <- win.child { val g = fltk.Grid(0, 0, 460, 50); g.setLayout(1, 7, 10, 10); g }
      // create the buttons
      bs   <- List("New", "Options", "About", "Help", "Quit").traverse(l => grid.button(0, 0, 80, 30, l))
      _    <- Resource.eval(grid.exec { g =>
                val List(b0, b1, b3, b4, b6) = bs.map(_.core): @unchecked
                // assign buttons to grid positions
                g.setWidget(b0, 0, 0)
                g.setWidget(b1, 0, 1); g.setColGap(1, 0)
                g.setWidget(b3, 0, 3)
                g.setWidget(b4, 0, 4); g.setColGap(4, 0)
                g.setWidget(b6, 0, 6)
                // set column weights for resizing (only empty columns resize)
                val weight = Seq(0, 0, 50, 0, 0, 50, 0)
                weight.zipWithIndex.foreach((wt, c) => g.setColWeight(c, wt))
                // grid.showGrid(true) // enable to display grid helper lines
              })
      // add content ...
      g1   <- win.child(fltk.Group(0, 50, 460, 200 - 50))
      // add more widgets ...
      _    <- Resource.eval(win.exec { w => w.resizable(g1.core); w.sizeRange(w.w, 100) } >> win.show)
    yield Ui(win, grid, bs)

  def awaitDone(ui: Ui): IO[Unit] = ui.win.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    def gaps(w: Int): IO[(Int, Int)] =
      gui.exec {
        win.core.resize(win.core.x, win.core.y, w, 200)
        grid.core.layout()
        val Seq(b0, b1, b3, b4, b6) = bs.map(_.core): @unchecked
        val bad = List(
          Option.when(!bs.forall(b => b.core.w == 80 && b.core.h == 30))("buttons keep their size"),
          Option.when(!(b0.x == 10 && b6.x + 80 == w - 10))(s"margins: ${b0.x}, ${w - b6.x - 80}"),
          Option.when(!(b1.x == b0.x + 90 && b4.x == b3.x + 90))("buttons in pairs, 10 px apart")
        ).flatten
        // the empty columns 2 and 5 (each followed by a 10 px gap) take the rest
        (bad, (b3.x - 10 - (b1.x + 80), b6.x - 10 - (b4.x + 80)))
      }.flatMap((bad, g) => Check(bad.isEmpty, bad.mkString("; ")).as(g))
    for
      (g2, g5) <- gaps(460)
      _ <- Check(math.abs(g2 - g5) <= 1, s"empty columns $g2 and $g5")
      (h2, h5) <- gaps(660)
      _ <- Check(math.abs(h2 - h5) <= 1 && h2 + h5 == g2 + g5 + 200, s"after resize: $h2 and $h5")
      _ <- gaps(460)
    yield ()
