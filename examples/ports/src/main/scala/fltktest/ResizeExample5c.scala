// Ported from FLTK `test/resize-example5c.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resize-example5c.cxx
//   Copyright 1998-2020 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

import ResizeArrows.harrow

/** FLTK test/resize-example5c.cxx, from the "How does resizing work?"
  * article: resize-example5b with the groups made invisible and the
  * resizable box under their border reduced to a thin yellow strip. A and C
  * grow by the same amount, B keeps its size.
  */
object ResizeExample5c:
  // window, simplex and arrow dimensions
  val (tlx, trx, tlw, ww)            = (35, 320, 260, 620)
  val (tly, lgy, tlh, lgh, lah, wh) = (35, 100, 65, 70, 35, 175)

  final class Simplex(val simplex: Group, val group: Group, val groupL: Group, val groupR: Group,
      val boxA: Frame, val boxB: Frame, val boxC: Frame, val boxI: Frame)

  def simplex(x: Int, y: Int, w: Int, h: Int, t: String): Simplex =
    val s = Group(x, y, w, h, t)
    s.box = BoxType.UpBox
    val group = Group(x + 10, y + 10, 240, 45)
    group.box = BoxType.UpBox
    def box(bx: Int, bw: Int, l: String): Frame =
      val b = Frame(x + bx, y + 20, bw, 25, l)
      b.box = BoxType.UpBox
      b

    val groupL = Group(x + 10, y + 15, 145, 35)
    groupL.box = BoxType.NoBox
    val boxA = box(20, 80, "A")
    val boxB = box(110, 40, "B")
    groupL.resizable(boxA)
    groupL.end()

    val groupR = Group(x + 155, y + 15, 95, 35)
    groupR.box = BoxType.NoBox
    val boxC = box(160, 80, "C")
    groupR.resizable(boxC)
    groupR.end()

    val d    = 20
    val boxI = Frame(x + 155 - d, y + 40, 2 * d, 5)
    boxI.box = BoxType.FlatBox
    boxI.color = Color.Yellow

    group.resizable(boxI)
    group.end()

    s.resizable(group)
    s.end()
    Simplex(s, group, groupL, groupR, boxA, boxB, boxC, boxI)

  def resizablesGroup(x: Int, y: Int, w: Int, h: Int): Group =
    val g = Group(x, y, w, h)
    val tl = simplex(x + tlx, y + tly, tlw, tlh, "Original")
    tl.simplex.align = Align.TopLeft

    val tr = simplex(x + trx, y + tly, tlw, tlh, "Horizontally Resized")
    tr.simplex.align = Align.TopLeft

    val lg = Group(x + tlx, y + lgy, tlw, lgh)
    lg.box = BoxType.NoBox
    lg.color = Color.White
    val la = harrow(tl.boxI.x, lg.y, tl.boxI.w, lah, "Initial\nwidth")
    lg.resizable(la)
    lg.end()

    val rg = Group(x + trx, y + lgy, tlw, lgh)
    rg.box = BoxType.NoBox
    rg.color = Color.White
    val ra = harrow(tr.boxI.x, rg.y, tr.boxI.w, lah, "Resized\nwidth")
    rg.resizable(ra)
    rg.end()

    g.resizable(tr.simplex)
    g.end()
    g

  def main(args: Array[String]): Unit =
    val window = DoubleWindow(ww, wh, "resize-example5c")
    window.color = Color.White
    val rs = resizablesGroup(0, 0, ww, wh)
    window.end()
    window.resizable(rs)
    window.sizeRange(ww, wh)
    window.show()
    window.setSize(ww + 90, wh)
    App.run()
