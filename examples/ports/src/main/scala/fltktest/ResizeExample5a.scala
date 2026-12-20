// Ported from FLTK `test/resize-example5a.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resize-example5a.cxx
//   Copyright 1998-2020 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

import ResizeArrows.harrow

/** FLTK test/resize-example5a.cxx, from the "How does resizing work?"
  * article: three boxes A, B, C in a group with no resizable of its own
  * (so it is its own), original and resized horizontally: all three scale in
  * proportion, B as well, which you may not want.
  */
object ResizeExample5a:
  // window, simplex and arrow dimensions
  val (tlx, trx, tlw, ww)            = (35, 320, 260, 620)
  val (tly, lgy, tlh, lgh, lah, wh) = (35, 100, 65, 70, 35, 175)

  final class Simplex(val simplex: Group, val group: Group, val boxA: Frame, val boxB: Frame, val boxC: Frame)

  def simplex(x: Int, y: Int, w: Int, h: Int, t: String): Simplex =
    val s = Group(x, y, w, h, t)
    s.box = BoxType.UpBox
    val group = Group(x + 10, y + 10, 240, 45)
    group.box = BoxType.UpBox
    def box(bx: Int, bw: Int, l: String): Frame =
      val b = Frame(x + bx, y + 20, bw, 25, l)
      b.box = BoxType.UpBox
      b
    val boxA = box(20, 80, "A")
    val boxB = box(110, 40, "B")
    val boxC = box(160, 80, "C")
    group.color = Color.Yellow
    group.end()
    s.resizable(group)
    s.end()
    Simplex(s, group, boxA, boxB, boxC)

  def resizablesGroup(x: Int, y: Int, w: Int, h: Int): Group =
    val g = Group(x, y, w, h)
    val tl = simplex(x + tlx, y + tly, tlw, tlh, "Original")
    tl.simplex.align = Align.TopLeft

    val tr = simplex(x + trx, y + tly, tlw, tlh, "Horizontally Resized")
    tr.simplex.align = Align.TopLeft

    val lg = Group(x + tlx, y + lgy, tlw, lgh)
    lg.box = BoxType.NoBox
    lg.color = Color.White
    val la = harrow(tl.group.x, lg.y, tl.group.w, lah, "Initial\nwidth")
    lg.resizable(la)
    lg.end()

    val rg = Group(x + trx, y + lgy, tlw, lgh)
    rg.box = BoxType.NoBox
    rg.color = Color.White
    val ra = harrow(tr.group.x, rg.y, tr.group.w, lah, "Resized\nwidth")
    rg.resizable(ra)
    rg.end()

    g.resizable(tr.simplex)
    g.end()
    g

  def main(args: Array[String]): Unit =
    val window = DoubleWindow(ww, wh, "resize-example5a")
    window.color = Color.White
    val rs = resizablesGroup(0, 0, ww, wh)
    window.end()
    window.resizable(rs)
    window.sizeRange(ww, wh)
    window.show()
    window.setSize(ww + 90, wh)
    App.run()
