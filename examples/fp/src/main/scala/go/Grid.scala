// Ported from go-fltk `examples/grid/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/grid/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/upstream/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/go/Grid.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package go

import cats.effect.{IO, Resource}
import cats.syntax.all.*

import fltk.effect.*
import harness.Check

/** go-fltk examples/grid (MIT, Piotr Wieczorek): five buttons in a 3x3 Grid.
  * A static layout: the program is the resource that builds it.
  */
object Grid extends harness.FpExample:
  def name    = "go/grid"
  def mirrors = Some("examples/upstream/src/main/scala/go/Grid.scala")

  final case class Ui(win: Window, grid: Widget[fltk.Grid], buttons: Seq[Button])

  private val cells = Seq((0, 0), (0, 2), (1, 1), (2, 0), (2, 2))

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      win     <- gui.window(320, 180, "")
      grid    <- win.child {
                   val g = fltk.Grid(0, 0, 320, 180)
                   g.setLayout(3, 3, 10, 10)
                   g.color = Color.White
                   g
                 }
      buttons <- Seq("New", "Options", "About", "Help", "Quit").traverse(l => grid.child(fltk.Button(0, 0, 0, 0, l)))
      _       <- Resource.eval(grid.exec { g =>
                   buttons.zip(cells).foreach { case (b, (r, c)) => g.setWidget(b.core, r, c, fltk.GridAlign.Fill) }
                   g.showGrid(false)
                 })
      _       <- Resource.eval(win.exec(_.resizable(grid.core)) >> win.show)
    yield Ui(win, grid, buttons)

  def awaitDone(ui: Ui): IO[Unit] = ui.win.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    gui.exec {
      val Seq(b0, b1, b2, b3, b4) = ui.buttons.map(_.core): @unchecked
      // Margin 10, gap 10: three columns sharing 320 - 20 - 20 px.
      assert(b0.x == 10 && b0.y == 10, s"New at ${b0.x},${b0.y}")
      assert(b1.y == b0.y && b1.x > b2.x && b2.x > b0.x, "columns out of order")
      assert(b3.x == b0.x && b4.x == b1.x && b4.y == b3.y && b3.y > b2.y && b2.y > b0.y, "rows out of order")
      assert(b0.w + b2.w + b4.w == 280 && b4.x + b4.w == 310, s"widths ${b0.w}/${b2.w}, right edge ${b4.x + b4.w}")
    } >>
      // a widget that isn't a child can't be placed (made and freed here)
      Resource.make(gui.exec(fltk.Group.unparented(fltk.Button(0, 0, 10, 10, "x"))))(b => gui.exec(b.delete())).use { other =>
        ui.grid.exec(_.setWidget(other, 5, 5)).attempt.flatMap {
          case Left(_: IllegalArgumentException) => IO.unit
          case r                                 => Check(false, s"setWidget outside the layout should throw, got $r")
        }
      }
