// Ported from FLTK `test/tile.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/tile.cxx
//   Copyright 1998-2023 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/Tile.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}

import fltk.effect.*
import fltk.{DoubleWindow, Frame as CFrame}
import harness.Check

/** FLTK test/tile.cxx in its default (FLTK 1.4) mode: five panes in an
  * Fl_Tile, one of them a child window, each at least 30x30, with the
  * top-left pane as the resizable. (`rs/tile` is the same program in its
  * CLASSIC_MODE: an inner resize box instead of size ranges.) No program
  * logic: the tile is built by core code, the window is a resource.
  */
object Tile extends harness.FpExample:
  def name    = "fltktest/tile"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/Tile.scala")

  private def pane(x: Int, y: Int, w: Int, h: Int, label: String, color: Int): CFrame =
    val b = CFrame(x, y, w, h, label)
    b.box = BoxType.DownBox
    b.color = Color.byIndex(color)
    b.labelSize = 36
    b.align = Align.Clip
    b

  final case class Parts(tile: fltk.Tile, box0: CFrame, w1: DoubleWindow, box2a: CFrame, box2b: CFrame, box3a: CFrame, box3b: CFrame):
    def panes = Seq[fltk.Widget](box0, w1, box2a, box2b, box3a, box3b)

  final case class Ui(window: Widget[DoubleWindow], parts: Parts)

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      built <- Support.built(gui) {
                 val window = DoubleWindow(300, 300, "")
                 window.box = BoxType.NoBox
                 window.makeResizable(true)

                 val tile = fltk.Tile(0, 0, 300, 300)
                 // tile.init_size_range(30, 30): all children's size shall be at least
                 // 30x30. cfltk has no init_size_range, so each child gets that range
                 // below, once they exist (FLTK gives new children the default range).

                 val box0 = pane(0, 0, 150, 150, "0", 9)
                 tile.resizable(box0)

                 val w1 = DoubleWindow(150, 0, 150, 150, "1")
                 w1.box = BoxType.NoBox
                 val box1 = CFrame(0, 0, 150, 150, "1\nThis is a child window")
                 box1.box = BoxType.DownBox
                 box1.color = Color.byIndex(19)
                 box1.labelSize = 18
                 box1.align = Align.Clip | Align.Inside | Align.Wrap
                 w1.resizable(box1)
                 w1.end()

                 val box2a = pane(0, 150, 70, 150, "2a", 12)
                 val box2b = pane(70, 150, 80, 150, "2b", 13)
                 val box3a = pane(150, 150, 150, 70, "3a", 12)
                 val box3b = pane(150, 150 + 70, 150, 80, "3b", 13)

                 tile.end()
                 for i <- 0 until tile.childCount do tile.sizeRangeByIndex(i, 30, 30, Int.MaxValue, Int.MaxValue)
                 window.end()
                 (window, Parts(tile, box0, w1, box2a, box2b, box3a, box3b))
               }
      (window, parts) = built
      _ <- Resource.eval(gui.exec { parts.w1.show(); window.core.sizeRange(90, 90) } >> window.show)
    yield Ui(window, parts)

  def awaitDone(ui: Ui): IO[Unit] = ui.window.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.parts.*
    import ResizeRule.{Rect, rectOf}
    def drag(x0: Int, y0: Int, x1: Int, y1: Int) = gui.exec(tile.moveIntersection(x0, y0, x1, y1))
    def check(cond: => Boolean, msg: => String) = gui.exec((cond, msg)).flatMap((ok, m) => Check(ok, m))
    def all = panes.map(p => rectOf(p)).mkString(" ")
    for
      // dragging the vertical border at x=150 moves it on both rows
      _ <- drag(150, 0, 180, 0)
      _ <- check(box0.w == 180 && w1.x == 180 && w1.w == 120 && box2b.w == 110 && box3a.x == 180,
             s"box0 ${rectOf(box0)}, w1 ${rectOf(w1)}, 2b ${rectOf(box2b)}, 3a ${rectOf(box3a)}")
      _ <- check(box2a.w == 70, s"2a ${rectOf(box2a)}")
      // ...but no pane gets narrower than 30: dragging it to 290 stops at 270
      _ <- drag(180, 0, 290, 0)
      _ <- check(box0.w == 270 && w1.w == 30 && box3b.w == 30, s"box0 ${rectOf(box0)}, w1 ${rectOf(w1)}")
      // dragging it far left keeps every pane at least 30 wide
      _ <- drag(270, 0, 5, 0)
      _ <- check(panes.forall(p => p.w >= 30 && p.h >= 30), all)
      // the same for the horizontal border at y=150
      _ <- drag(0, 150, 0, 295)
      _ <- check(panes.forall(p => p.w >= 30 && p.h >= 30), all)
      // the panes still cover the tile exactly
      _ <- check(panes.map(p => p.w * p.h).sum == 300 * 300, all)

      // A wider window: box0 is the resizable, so it takes the extra width.
      before <- gui.exec((rectOf(box0), rectOf(w1)))
      (before0, beforeW1) = before
      _ <- Support.resizeWindow(ui.window, 400, 300)
      _ <- check(tile.w == 400 && box0.w == before0.w + 100 && w1.x == beforeW1.x + 100 && w1.w == beforeW1.w,
             s"box0 ${rectOf(box0)} (was $before0), w1 ${rectOf(w1)} (was $beforeW1)")
    yield ()
