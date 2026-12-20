// Ported from FLTK `test/resize-example5b.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resize-example5b.cxx
//   Copyright 1998-2020 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

import ResizeArrows.harrow

/** FLTK test/resize-example5b.cxx, from the "How does resizing work?"
  * article: A and B in one group, C in another, each group with its own
  * resizable (A and C), plus a small resizable box under the border between
  * the groups: resized horizontally, the two groups share the extra width
  * and A and C grow by the same amount while B keeps its size.
  */
object ResizeExample5b:
  // window, simplex and arrow dimensions
  val (tlx, trx, tlw, ww)            = (35, 320, 260, 620)
  val (tly, lgy, tlh, lgh, lah, wh) = (35, 125, 90, 70, 35, 200)

  final class Simplex(val simplex: Group, val group: Group, val groupL: Group, val groupR: Group,
      val boxA: Frame, val boxB: Frame, val boxC: Frame, val boxI: Frame)

  def simplex(x: Int, y: Int, w: Int, h: Int, t: String): Simplex =
    val s = Group(x, y, w, h, t)
    s.box = BoxType.UpBox
    val group = Group(x + 10, y + 10, 240, 70)
    group.box = BoxType.UpBox
    def box(bx: Int, bw: Int, l: String): Frame =
      val b = Frame(x + bx, y + 20, bw, 25, l)
      b.box = BoxType.UpBox
      b

    val groupL = Group(x + 10, y + 15, 145, 35, "AB group")
    groupL.align = Align.BottomLeft
    groupL.box = BoxType.UpBox
    groupL.color = Color.Red
    groupL.labelColor = Color.Red
    val boxA = box(20, 80, "A")
    boxA.color = Color.Yellow
    val boxB = box(110, 40, "B")
    groupL.resizable(boxA)
    groupL.end()

    val groupR = Group(x + 155, y + 15, 95, 35, "C group")
    groupR.align = Align.BottomRight
    groupR.box = BoxType.UpBox
    groupR.color = Color.Blue
    groupR.labelColor = Color.Blue
    val boxC = box(160, 80, "C")
    boxC.color = Color.Yellow
    groupR.resizable(boxC)
    groupR.end()

    val d    = 20
    val boxI = Frame(x + 155 - d, y + 55, 2 * d, 10)
    boxI.box = BoxType.UpBox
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
    val window = DoubleWindow(ww, wh, "resize-example5b")
    window.color = Color.White
    val rs = resizablesGroup(0, 0, ww, wh)
    window.end()
    window.resizable(rs)
    window.sizeRange(ww, wh)
    window.show()
    window.setSize(ww + 90, wh)
    App.run()
