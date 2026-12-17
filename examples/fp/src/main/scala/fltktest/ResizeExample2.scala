// Ported from FLTK `test/resize-example2.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resize-example2.cxx
//   Copyright 1998-2020 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/ResizeExample2.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}

import fltk.*
import fltk.effect.{Gui, closeRequested}

import ResizeArrows.{harrow, varrow}

/** FLTK test/resize-example2.cxx, from the "How does resizing work?"
  * article: like resize-example1, but the middle box of each group is its
  * resizable. Only that box and the rows and columns crossing it grow; the
  * boxes around it keep their size. Arrows show the resizable's initial and
  * resized width and height.
  */
object ResizeExample2 extends harness.FpExample:
  def name    = "fltktest/resize_example2"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/ResizeExample2.scala")

  // inner box dimensions
  val (ax, bx, cx, dx, nx, aw, rw, mw) = (0, 35, 70, 105, 140, 35, 70, 140)
  val (ay, ey, gy, iy, my, ah, rh, nh) = (0, 35, 70, 105, 140, 35, 70, 175)
  // resize box and arrow group dimensions
  val (tlx, trx, tgx, tlw, tgw, taw) = (35, 245, 420, 175, 140, 35)
  val (tly, bly, lgy, tlh, lgh, lah) = (35, 245, 420, 175, 105, 35)
  // window dimensions
  val (ww, wh) = (560, 525)

  final class Resizebox(val group: Group, val boxes: Map[String, Frame]):
    def mBox: Frame = boxes("resizable")

  private var resizables = Map.empty[Widget, Option[Widget]]

  def resizebox(x: Int, y: Int, w: Int, h: Int, t: String): Resizebox =
    val g = Group(x, y, w, h, t)
    g.align = Align.TopLeft
    g.box = BoxType.UpBox
    def b(ox: Int, oy: Int, ow: Int, oh: Int, l: String, c: Int): (String, Frame) =
      val f = Frame(x + ox, y + oy, ow, oh, l)
      f.box = BoxType.EngravedBox // FL_FRAME_BOX
      f.color = Color.byIndex(c)
      l -> f
    val boxes = Map(
      b(ax, ay, aw, ah, "A", 14), b(bx, ay, aw, ah, "B", 9), b(cx, ay, aw, ah, "C", 10), b(dx, ay, aw, ah, "D", 11),
      b(ax, ey, aw, ah, "E", 9), b(bx, ey, rw, rh, "resizable", 3), b(dx, ey, aw, ah, "F", 12),
      b(ax, gy, aw, ah, "G", 10), b(dx, gy, aw, ah, "H", 13),
      b(ax, iy, aw, ah, "I", 11), b(bx, iy, aw, ah, "J", 12), b(cx, iy, aw, ah, "K", 13), b(dx, iy, aw, ah, "L", 14),
      b(ax, my, mw, ah, "M", 12), b(nx, ay, aw, nh, "N", 13),
    )
    g.end()
    g.resizable(boxes("resizable"))
    resizables += g -> Some(boxes("resizable"))
    Resizebox(g, boxes)

  var window: DoubleWindow = null
  var tl, tr, bl, br: Resizebox = null
  var la, ra, ta, ba: Frame     = null
  private var layout: ResizeRule.Node = null

  def resizablesGroup(x: Int, y: Int, w: Int, h: Int): Group =
    val g = Group(x, y, w, h)
    g.box = BoxType.UpBox
    g.color = Color.White

    tl = resizebox(x + tlx, y + tly, tlw, tlh, "Original Size")
    tl.group.makeResizable(false)
    resizables += tl.group -> None
    tr = resizebox(x + trx, y + tly, tlw, tlh, "Horizontally Resized")
    bl = resizebox(x + tlx, y + bly, tlw, tlh, "Vertically Resized")
    br = resizebox(x + trx, y + bly, tlw, tlh, "Horizontally and Vertically Resized")

    def arrowGroup(gx: Int, gy: Int, gw: Int, gh: Int)(arrow: Group => Frame): Frame =
      val ag = Group(gx, gy, gw, gh)
      ag.box = BoxType.NoBox
      ag.color = Color.White
      val a = arrow(ag)
      ag.resizable(a)
      resizables += ag -> Some(a)
      ag.end()
      a
    var lgY = 0
    la = arrowGroup(x + tlx, y + lgy, tlw, lgh) { lg => lgY = lg.y; harrow(bl.mBox.x, lg.y, bl.mBox.w, lah, "Initial\nwidth") }
    ra = arrowGroup(x + trx, y + lgy, tlw, lgh)(_ => harrow(br.mBox.x, lgY, bl.mBox.w, lah, "Resized\nwidth"))
    ta = arrowGroup(x + tgx, y + tly, tgw, tlh)(tg => varrow(tg.x, tr.mBox.y, taw, tr.mBox.h, "Initial\nheight"))
    ba = arrowGroup(x + tgx, y + bly, tgw, tlh)(bg => varrow(bg.x, br.mBox.y, taw, br.mBox.h, "Resized\nheight"))

    g.resizable(br.group)
    resizables += g -> Some(br.group)
    g.end()
    g

  type Ui = fltk.effect.Widget[DoubleWindow]

  /** The layout is built by core code (the article's nested groups), the
    * window is a resource; there is no program logic.
    */
  def ui(gui: Gui): Resource[IO, Ui] =
    Support.window(gui) {
      resizables = Map.empty
      window = DoubleWindow(ww, wh, "resize-example2")
      window.color = Color.White
      val rs = resizablesGroup(0, 0, ww, wh)
      window.end()
      window.resizable(rs)
      resizables += window -> Some(rs)
      window.sizeRange(ww, wh)
      layout = ResizeRule.snapshot(window, resizables)
      window
    }.evalTap { _ =>
      gui.exec {
        window.show()
        window.setSize(ww + 140, wh + 35)
      }
    }

  def awaitDone(ui: Ui): IO[Unit] = ui.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ResizeRule.{Rect, rectOf}
    Support.resizeWindow(ui, ww + 140, wh + 35) >>
    gui.exec {
      // The outer groups resize as in resize-example1 (the bottom-right one is
      // the resizable)...
      assert(rectOf(tr.group) == Rect(245, 35, 315, 175), s"TR ${rectOf(tr.group)}")
      assert(rectOf(br.group) == Rect(245, 245, 315, 210), s"BR ${rectOf(br.group)}")
      // ...but inside, only the resizable box (x 280..350) takes the 140 extra
      // pixels: A left of it keeps its place and size, B and C cross it and
      // stretch, D and N right of it keep their size and move.
      val (a, bb, c, d, n, m) = (tr.boxes("A"), tr.boxes("B"), tr.boxes("C"), tr.boxes("D"), tr.boxes("N"), tr.mBox)
      assert(rectOf(a) == Rect(245, 35, 35, 35), s"A ${rectOf(a)}")
      assert(rectOf(m) == Rect(280, 70, 210, 70), s"resizable ${rectOf(m)}")
      assert(rectOf(bb) == Rect(280, 35, 105, 35) && rectOf(c) == Rect(385, 35, 105, 35), s"B ${rectOf(bb)} C ${rectOf(c)}")
      assert(rectOf(d) == Rect(490, 35, 35, 35) && rectOf(n) == Rect(525, 35, 35, 175), s"D ${rectOf(d)} N ${rectOf(n)}")
      // the "Resized width" arrow spans the resized box
      assert(ra.x == br.mBox.x && ra.w == br.mBox.w, s"arrow ${rectOf(ra)}, box ${rectOf(br.mBox)}")
      assert(ba.y == br.mBox.y && ba.h == br.mBox.h, s"arrow ${rectOf(ba)}, box ${rectOf(br.mBox)}")
    } >>
    Support.checkSizes(ui, layout, (ww + 300, wh + 120), (ww, wh)) >>
    gui.exec {
      assert(rectOf(br.mBox) == Rect(245 + bx, 245 + ey, rw, rh), "not back to the original layout")
    }
