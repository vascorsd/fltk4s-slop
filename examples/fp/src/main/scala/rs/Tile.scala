// Ported from fltk-rs `fltk/examples/tile.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/tile.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/Tile.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}

import fltk.defaultFill
import fltk.effect.*
import harness.Check

/** fltk-rs examples/tile.rs (FLTK's test/tile.cxx): resizable panes, one of
  * them a child window, with a resize box keeping borders away from the
  * edges. A static layout: the tree is built by core code, the program is a
  * resource.
  */
object Tile extends harness.FpExample:
  def name    = "rs/tile"
  def mirrors = Some("examples/upstream/src/main/scala/rs/Tile.scala")

  final case class Panes(tile: fltk.Tile, box0: fltk.Frame, box2a: fltk.Frame, box2b: fltk.Frame, w1: fltk.Window)
  final case class Ui(win: Window, p: Panes)

  private def pane(x: Int, y: Int, w: Int, h: Int, label: String, color: Int): fltk.Frame =
    val b = fltk.Frame(x, y, w, h, label)
    b.box = BoxType.DownBox
    b.color = Color.byIndex(color)
    b.labelSize = 36
    b.align = Align.Clip
    b

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      built <- PortKit.built(gui) {
                 val window = fltk.Window().withSize(300, 300)
                 window.box = BoxType.NoBox
                 window.makeResizable(true)

                 val (dx, dy) = (20, 20)
                 val tile = fltk.Tile.defaultFill()
                 val r = fltk.Frame(tile.x + dx, tile.y + dy, tile.w - 2 * dx, tile.h - 2 * dy)
                 tile.resizable(r)

                 val box0 = pane(0, 0, 150, 150, "0", 9)

                 val w1 = fltk.Window(150, 0, 150, 150, "1")
                 w1.box = BoxType.NoBox
                 val box1 = fltk.Frame(0, 0, 150, 150, "1\nThis is a child window")
                 box1.box = BoxType.DownBox
                 box1.color = Color.byIndex(19)
                 box1.labelSize = 18
                 box1.align = Align.Clip | Align.Inside | Align.Wrap
                 w1.resizable(box1)
                 w1.end()

                 val box2a = pane(0, 150, 70, 150, "2a", 12)
                 val box2b = pane(70, 150, 80, 150, "2b", 13)
                 pane(150, 150, 150, 70, "3a", 12)
                 pane(150, 150 + 70, 150, 80, "3b", 13)

                 tile.end()
                 window.end()
                 w1.show()
                 (window, Panes(tile, box0, box2a, box2b, w1))
               }
      (win, p) = built
      _     <- Resource.eval(win.show)
    yield Ui(win, p)

  def awaitDone(ui: Ui): IO[Unit] = ui.win.closeRequested

  // Moving the vertical border at x=150 (what dragging does) resizes the
  // panes on both sides, the child window included.
  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.p.*
    for
      r <- gui.exec { tile.moveIntersection(150, 0, 180, 0); (box0.w, box2b.w, w1.x, w1.w, box2a.w) }
      (b0, b2b, wx, ww, b2a) = r
      _ <- Check(b0 == 180 && b2b == 110 && wx == 180 && ww == 120, s"box0 w=$b0, 2b w=$b2b, w1 x=$wx w=$ww")
      _ <- Check(b2a == 70, s"2a w=$b2a")
    yield ()
