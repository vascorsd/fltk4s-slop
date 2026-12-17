// Ported from fltk-rs `fltk/examples/tile.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/tile.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/tile.rs (FLTK's test/tile.cxx): resizable panes, one of
  * them a child window, with a resize box keeping borders away from the edges.
  */
object Tile extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/tile.rs")

  private var tile: fltk.Tile = null
  private var box0: Frame     = null
  private var box2a: Frame    = null
  private var box2b: Frame    = null
  private var w1: Window      = null

  private def pane(x: Int, y: Int, w: Int, h: Int, label: String, color: Int): Frame =
    val b = Frame(x, y, w, h, label)
    b.box = BoxType.DownBox
    b.color = Color.byIndex(color)
    b.labelSize = 36
    b.align = Align.Clip
    b

  def run(): Unit =
    val window = Window().withSize(300, 300)
    window.box = BoxType.NoBox
    window.makeResizable(true)

    val (dx, dy) = (20, 20)
    tile = fltk.Tile.defaultFill()
    val r = Frame(tile.x + dx, tile.y + dy, tile.w - 2 * dx, tile.h - 2 * dy)
    tile.resizable(r)

    box0 = pane(0, 0, 150, 150, "0", 9)

    w1 = Window(150, 0, 150, 150, "1")
    w1.box = BoxType.NoBox
    val box1 = Frame(0, 0, 150, 150, "1\nThis is a child window")
    box1.box = BoxType.DownBox
    box1.color = Color.byIndex(19)
    box1.labelSize = 18
    box1.align = Align.Clip | Align.Inside | Align.Wrap
    w1.resizable(box1)
    w1.end()

    box2a = pane(0, 150, 70, 150, "2a", 12)
    box2b = pane(70, 150, 80, 150, "2b", 13)
    pane(150, 150, 150, 70, "3a", 12)
    pane(150, 150 + 70, 150, 80, "3b", 13)

    tile.end()
    window.end()
    w1.show()
    window.show()
    App.run()

  // Moving the vertical border at x=150 (what dragging does) resizes the
  // panes on both sides, the child window included.
  override def selfTest(): Unit =
    tile.moveIntersection(150, 0, 180, 0)
    assert(box0.w == 180 && box2b.w == 110 && w1.x == 180 && w1.w == 120,
      s"box0 w=${box0.w}, 2b w=${box2b.w}, w1 x=${w1.x} w=${w1.w}")
    assert(box2a.w == 70, s"2a w=${box2a.w}")
