// Ported from FLTK `test/resize-example2.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resize-example2.cxx
//   Copyright 1998-2020 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

import ResizeArrows.{harrow, varrow}

/** FLTK test/resize-example2.cxx, from the "How does resizing work?"
  * article: like resize-example1, but the middle box of each group is its
  * resizable. Only that box and the rows and columns crossing it grow; the
  * boxes around it keep their size. Arrows show the resizable's initial and
  * resized width and height.
  */
object ResizeExample2:
  // inner box dimensions
  val (ax, bx, cx, dx, nx, aw, rw, mw) = (0, 35, 70, 105, 140, 35, 70, 140)
  val (ay, ey, gy, iy, my, ah, rh, nh) = (0, 35, 70, 105, 140, 35, 70, 175)
  // resize box and arrow group dimensions
  val (tlx, trx, tgx, tlw, tgw, taw) = (35, 245, 420, 175, 140, 35)
  val (tly, bly, lgy, tlh, lgh, lah) = (35, 245, 420, 175, 105, 35)
  // window dimensions
  val (ww, wh) = (560, 525)

  final class Resizebox(val group: Group, val mBox: Frame)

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
    Resizebox(g, boxes("resizable"))

  def resizablesGroup(x: Int, y: Int, w: Int, h: Int): Group =
    val g = Group(x, y, w, h)
    g.box = BoxType.UpBox
    g.color = Color.White

    val tl = resizebox(x + tlx, y + tly, tlw, tlh, "Original Size")
    tl.group.makeResizable(false)
    val tr = resizebox(x + trx, y + tly, tlw, tlh, "Horizontally Resized")
    val bl = resizebox(x + tlx, y + bly, tlw, tlh, "Vertically Resized")
    val br = resizebox(x + trx, y + bly, tlw, tlh, "Horizontally and Vertically Resized")

    def arrowGroup(gx: Int, gy: Int, gw: Int, gh: Int)(arrow: Group => Frame): Frame =
      val ag = Group(gx, gy, gw, gh)
      ag.box = BoxType.NoBox
      ag.color = Color.White
      val a = arrow(ag)
      ag.resizable(a)
      ag.end()
      a
    var lgY = 0
    arrowGroup(x + tlx, y + lgy, tlw, lgh) { lg => lgY = lg.y; harrow(bl.mBox.x, lg.y, bl.mBox.w, lah, "Initial\nwidth") }
    arrowGroup(x + trx, y + lgy, tlw, lgh)(_ => harrow(br.mBox.x, lgY, bl.mBox.w, lah, "Resized\nwidth"))
    arrowGroup(x + tgx, y + tly, tgw, tlh)(tg => varrow(tg.x, tr.mBox.y, taw, tr.mBox.h, "Initial\nheight"))
    arrowGroup(x + tgx, y + bly, tgw, tlh)(bg => varrow(bg.x, br.mBox.y, taw, br.mBox.h, "Resized\nheight"))

    g.resizable(br.group)
    g.end()
    g

  def main(args: Array[String]): Unit =
    val window = DoubleWindow(ww, wh, "resize-example2")
    window.color = Color.White
    val rs = resizablesGroup(0, 0, ww, wh)
    window.end()
    window.resizable(rs)
    window.sizeRange(ww, wh)
    window.show()
    window.setSize(ww + 140, wh + 35)
    App.run()
