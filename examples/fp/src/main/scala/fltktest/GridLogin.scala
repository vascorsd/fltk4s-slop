// Ported from FLTK `test/grid_login.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/grid_login.cxx
//   Copyright 2021 by Albrecht Schlosser
//   Copyright 2022-2023 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/GridLogin.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}
import cats.syntax.all.*

import fltk.effect.*
import fltk.GridAlign
import harness.Check

/** FLTK test/grid_login.cxx: the same login form as fltktest/flex_login,
  * laid out with one 6x6 `Fl_Grid` (cells spanning rows/columns, per-row and
  * per-column gaps and weights). No program logic: widgets are resources.
  */
object GridLogin extends harness.FpExample:
  def name    = "fltktest/grid_login"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/GridLogin.scala")

  final case class Ui(win: Widget[fltk.DoubleWindow], grid: Widget[fltk.Grid], ibox: Frame, title: Frame, i1: Input, i2: Input, btr: Button, btl: Button)

  def ui(gui: Gui): Resource[IO, Ui] =
    def place(grid: Widget[fltk.Grid])(f: fltk.Grid => Unit) = Resource.eval(grid.exec(f))
    for
      win  <- gui.window(fltk.DoubleWindow(480, 200, "Fl_Grid \"Login\" Layout"))
      // Fl_Grid of 6 x 6 cells, margin 2 and gap 2
      grid <- win.child { val g = fltk.Grid(5, 5, 470, 190); g.setLayout(6, 6, 2, 2); g } // 6 rows, 6 columns, margin 2, gap 2

      // image (150x200) in left column
      ibox <- grid.child { val b = fltk.Frame(0, 0, 150, 200, "Image"); b.box = BoxType.BorderBox; b.color = Color.rgb(0, 200, 0); b }
      _    <- place(grid)(_.setWidget(ibox.core, 1 until 5, 1 until 2, GridAlign.Center))

      // the title spans 2 columns (3 - 4)
      title <- grid.child {
                 val t = fltk.Frame(0, 0, 200, 60)
                 t.label = "Welcome to Fl_Grid"
                 t.align = Align.Center
                 t.labelFont = Font.HelveticaBoldItalic // FL_BOLD + FL_ITALIC
                 t.labelSize = 16
                 t
               }
      _    <- place(grid) { g =>
                g.setWidget(title.core, 1 until 2, 3 until 5, GridAlign.Horizontal | GridAlign.Center)
                g.setColWidth(2, 90) // placeholder for labels
              }

      // input widgets with fixed height and horizontal stretching
      i1   <- grid.child(fltk.Input(0, 0, 150, 30, "Username:"))
      _    <- place(grid) { g => g.setWidget(i1.core, 2 until 3, 3 until 5, GridAlign.Horizontal); g.setRowGap(2, 10) } // gap below username
      i2   <- grid.child(fltk.Input(0, 0, 150, 30, "Password:"))
      _    <- place(grid) { g => g.setWidget(i2.core, 3 until 4, 3 until 5, GridAlign.Horizontal); g.setRowGap(3, 10) } // gap below password

      // register and login buttons
      btr  <- grid.button(0, 0, 80, 30, "Register")
      _    <- place(grid) { g => g.setWidget(btr.core, 4 until 5, 3 until 4, GridAlign.Horizontal); g.setColGap(3, 20) } // gap right of the register button
      btl  <- grid.button(0, 0, 80, 30, "Login")
      _    <- place(grid) { g =>
                g.setWidget(btl.core, 4 until 5, 4 until 5, GridAlign.Horizontal)
                // set column and row weights for resizing behavior (optional)
                val cw = Seq(20, 0, 0, 10, 10, 20) // column weights
                val rw = Seq(10, 0, 0, 0, 0, 10)   // row weights
                cw.zipWithIndex.foreach((wt, c) => g.setColWeight(c, wt))
                rw.zipWithIndex.foreach((wt, r) => g.setRowWeight(r, wt))
                g.layout()
                // grid.debug(1)
                // grid.showGrid(true) // enable to display grid helper lines
              }
      _    <- Resource.eval(gui.exec {
                grid.core.color = Color.rgb(250, 250, 250)
                val w = win.core
                w.color = Color.rgb(250, 250, 250)
                w.resizable(grid.core)
                w.resize(0, 0, 600, 300) // same size as flex_login
                w.sizeRange(550, 250)
              } >> win.show)
    yield Ui(win, grid, ibox, title, i1, i2, btr, btl)

  def awaitDone(ui: Ui): IO[Unit] = ui.win.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    def check(w: Int, h: Int): IO[Int] =
      gui.exec {
        win.core.resize(win.core.x, win.core.y, w, h)
        grid.core.layout()
        val (g, ib, t, a, b, r, l) = (grid.core, ibox.core, title.core, i1.core, i2.core, btr.core, btl.core)
        val bad = List(
          Option.when(!(g.w == w - 10 && g.h == h - 10))(s"grid ${g.w}x${g.h}"),
          // centered in its cells, the image keeps its size
          Option.when(!(ib.w == 150 && ib.h == 200))(s"image ${ib.w}x${ib.h}"),
          // title, inputs and buttons fill columns 3-4 horizontally, keeping their height
          Option.when(!(t.h == 60 && a.h == 30 && b.h == 30 && r.h == 30))("heights"),
          Option.when(!(t.x == a.x && t.w == a.w && b.x == a.x && b.w == a.w))(s"title ${t.x},${t.w} input ${a.x},${a.w}"),
          Option.when(!(r.x == a.x && l.x + l.w == a.x + a.w))(s"buttons ${r.x} ${l.x + l.w}"),
          Option.when(l.x - (r.x + r.w) != 20)(s"gap between the buttons: ${l.x - r.x - r.w}"),
          Option.when(!(b.y - (a.y + a.h) == 10 && r.y - (b.y + b.h) == 10))("10 px row gaps"),
          // the labels' column (2) is 90 wide: between the image and the inputs
          Option.when(a.x - (ib.x + 150) < 90)(s"label column: ${a.x - ib.x - 150}")
        ).flatten
        (bad, a.w)
      }.flatMap((bad, iw) => Check(bad.isEmpty, s"${w}x$h: ${bad.mkString("; ")}").as(iw))
    for
      wide <- check(600, 300)
      w2   <- check(800, 400)
      _    <- Check(w2 > wide, "inputs don't stretch with the window")
      _    <- check(600, 300)
    yield ()
