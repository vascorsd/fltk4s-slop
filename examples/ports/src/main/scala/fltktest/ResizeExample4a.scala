// Ported from FLTK `test/resize-example4a.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resize-example4a.cxx
//   Copyright 1998-2020 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

import ResizeArrows.harrow

/** FLTK test/resize-example4a.cxx, from the "How does resizing work?"
  * article: a row of "btn", "input", "btn", "input" boxes, original and
  * resized horizontally. Only the last input is resizable, so the first
  * input can't grow.
  */
object ResizeExample4a:
  // window, simplex and arrow dimensions
  val (tlx, trx, tlw, ww)            = (35, 320, 260, 620)
  val (tly, lgy, tlh, lgh, lah, wh) = (35, 100, 65, 70, 35, 200)

  final class Simplex(val group: Group, val button1: Frame, val input1: Frame, val button2: Frame, val input2: Frame)

  def simplex(x: Int, y: Int, w: Int, h: Int, t: String): Simplex =
    val s = Group(x, y, w, h, t)
    s.box = BoxType.UpBox
    val group = Group(x + 10, y + 10, 240, 45)
    group.box = BoxType.NoBox
    def box(bx: Int, bw: Int, l: String): Frame =
      val b = Frame(x + bx, y + 20, bw, 25, l)
      b.box = BoxType.UpBox
      b
    val button1 = box(20, 40, "btn")
    val input1  = box(70, 50, "input")
    val button2 = box(140, 40, "btn")
    val input2  = box(190, 50, "input")
    input2.color = Color.Yellow
    group.resizable(input2)
    group.end()
    s.resizable(group)
    s.end()
    Simplex(s, button1, input1, button2, input2)

  def resizablesGroup(x: Int, y: Int, w: Int, h: Int): Group =
    val g = Group(x, y, w, h)
    val tl = simplex(x + tlx, y + tly, tlw, tlh, "Original")
    tl.group.align = Align.TopLeft

    val tr = simplex(x + trx, y + tly, tlw, tlh, "Horizonally Resized") // sic
    tr.group.align = Align.TopLeft

    val lg = Group(x + tlx, y + lgy, tlw, lgh)
    lg.box = BoxType.NoBox
    lg.color = Color.White
    val la = harrow(tl.input2.x, lg.y, tl.input2.w, lah, "Initial\nwidth")
    lg.resizable(la)
    lg.end()

    val rg = Group(x + trx, y + lgy, tlw, lgh)
    rg.box = BoxType.NoBox
    rg.color = Color.White
    val ra = harrow(tr.input2.x, rg.y, tr.input2.w, lah, "Resized\nwidth")
    rg.resizable(ra)
    rg.end()

    g.resizable(tr.group)
    g.end()
    g

  def main(args: Array[String]): Unit =
    val window = DoubleWindow(ww, wh, "resize-example4a")
    window.color = Color.White
    val rs = resizablesGroup(0, 0, ww, wh)
    window.end()
    window.resizable(rs)
    window.sizeRange(ww, wh)
    window.show()
    window.setSize(ww + 90, wh)
    App.run()
