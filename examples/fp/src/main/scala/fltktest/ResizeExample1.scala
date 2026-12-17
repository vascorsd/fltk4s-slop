// Ported from FLTK `test/resize-example1.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resize-example1.cxx
//   Copyright 1998-2020 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/ResizeExample1.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}

import fltk.*
import fltk.effect.{Gui, closeRequested}

import ResizeArrows.{harrow, varrow}

/** FLTK test/resize-example1.cxx, from the "How does resizing work?"
  * article: the same group of 15 boxes four times, at its original size and
  * resized horizontally, vertically and both ways. The group itself is its
  * resizable, so every box scales in proportion. Arrows show the initial and
  * resized width and height.
  */
object ResizeExample1 extends harness.FpExample:
  def name    = "fltktest/resize_example1"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/ResizeExample1.scala")

  // inner box dimensions
  val (ax, bx, cx, dx, nx, aw, rw, mw) = (0, 35, 70, 105, 140, 35, 70, 140)
  val (ay, ey, gy, iy, my, ah, rh, nh) = (0, 35, 70, 105, 140, 35, 70, 175)
  // resize box and arrow group dimensions
  val (tlx, trx, tgx, tlw, tgw, taw) = (35, 245, 420, 175, 140, 35)
  val (tly, bly, lgy, tlh, lgh, lah) = (35, 245, 420, 175, 105, 35)
  // window dimensions
  val (ww, wh) = (560, 525)

  final class Resizebox(val group: Group, val boxes: Map[String, Frame])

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
      b(ax, ey, aw, ah, "E", 9), b(bx, ey, rw, rh, " ", 8), b(dx, ey, aw, ah, "F", 12),
      b(ax, gy, aw, ah, "G", 10), b(dx, gy, aw, ah, "H", 13),
      b(ax, iy, aw, ah, "I", 11), b(bx, iy, aw, ah, "J", 12), b(cx, iy, aw, ah, "K", 13), b(dx, iy, aw, ah, "L", 14),
      b(ax, my, mw, ah, "M", 12), b(nx, ay, aw, nh, "N", 13),
    )
    g.end()
    g.makeResizable(true)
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
    la = arrowGroup(x + tlx, y + lgy, tlw, lgh)(lg => harrow(lg.x, lg.y, lg.w, lah, "Initial\nwidth"))
    ra = arrowGroup(x + trx, y + lgy, tlw, lgh)(rg => harrow(rg.x, rg.y, rg.w, lah, "Resized\nwidth"))
    ta = arrowGroup(x + tgx, y + tly, tgw, tlh)(_ => varrow(x + tgx, y + tly, taw, tlh, "Initial\nheight"))
    ba = arrowGroup(x + tgx, y + bly, tgw, tlh)(_ => varrow(x + tgx, y + bly, taw, tlh, "Resized\nheight"))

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
      window = DoubleWindow(ww, wh, "resize-example1")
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
      // run() made the window 140 wider and 35 taller. The resizable is the
      // bottom-right group, so the right column takes all the extra width and
      // the bottom row all the extra height.
      assert(rectOf(tl.group) == Rect(35, 35, 175, 175), s"TL ${rectOf(tl.group)}")
      assert(rectOf(tr.group) == Rect(245, 35, 315, 175), s"TR ${rectOf(tr.group)}")
      assert(rectOf(bl.group) == Rect(35, 245, 175, 210), s"BL ${rectOf(bl.group)}")
      assert(rectOf(br.group) == Rect(245, 245, 315, 210), s"BR ${rectOf(br.group)}")
      // each group is its own resizable: 175 -> 315 wide scales every column 1.8x
      assert(tr.boxes("A").w == 63 && tr.boxes("N").x == 245 + 252, s"A ${rectOf(tr.boxes("A"))}, N ${rectOf(tr.boxes("N"))}")
      assert(tl.boxes("A").w == 35, "the original-size group was resized")
      assert(rectOf(ra) == Rect(245, 455, 315, 35), s"resized-width arrow ${rectOf(ra)}")
    } >>
    Support.checkSizes(ui, layout, (ww + 300, wh + 120), (ww, wh)) >>
    gui.exec {
      assert(rectOf(br.boxes("N")) == Rect(245 + nx, 245 + ay, aw, nh), "not back to the original layout")
    }
