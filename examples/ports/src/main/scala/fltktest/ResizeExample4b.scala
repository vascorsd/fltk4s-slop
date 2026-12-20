// Ported from FLTK `test/resize-example4b.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resize-example4b.cxx
//   Copyright 1998-2020 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

import ResizeArrows.harrow

/** FLTK test/resize-example4b.cxx, from the "How does resizing work?"
  * article: the row of resize-example4a split into two groups, each with
  * its input as resizable. The outer group's resizable is left at FLTK's
  * default, the group itself, so its two halves scale in proportion and
  * each gives its share to its input: both inputs grow.
  */
object ResizeExample4b:
  // window, complex and arrow dimensions
  val (tlx, trx, tlw, ww)            = (35, 320, 260, 620)
  val (tly, lgy, tlh, lgh, lah, wh) = (35, 100, 65, 80, 35, 200)

  final class Complex(val group: Group, val button1: Frame, val input1: Frame, val button2: Frame, val input2: Frame)

  def complex(x: Int, y: Int, w: Int, h: Int, t: String): Complex =
    val c = Group(x, y, w, h, t)
    c.box = BoxType.UpBox
    def box(bx: Int, bw: Int, l: String): Frame =
      val b = Frame(x + bx, y + 20, bw, 25, l)
      b.box = BoxType.UpBox
      b
    val lg = Group(x + 10, y + 10, 120, 45)
    lg.box = BoxType.UpBox
    val button1 = box(20, 40, "btn")
    val input1  = box(70, 50, "input")
    input1.color = Color.Yellow
    lg.resizable(input1)
    lg.end()

    val rg = Group(x + 130, y + 10, 120, 45)
    rg.box = BoxType.UpBox
    val button2 = box(140, 40, "btn")
    val input2  = box(190, 50, "input")
    input2.color = Color.Yellow
    rg.resizable(input2)
    rg.end()
    c.end()
    Complex(c, button1, input1, button2, input2)

  def resizablesGroup(x: Int, y: Int, w: Int, h: Int): Group =
    val g = Group(x, y, w, h)
    val tl = complex(x + tlx, y + tly, tlw, tlh, "Original")
    tl.group.align = Align.TopLeft

    val tr = complex(x + trx, y + tly, tlw, tlh, "Horizonally Resized") // sic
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

    val rg0 = Group(x + trx, y + lgy, tlw / 2, lgh)
    rg0.box = BoxType.NoBox
    rg0.color = Color.White
    rg0.end()

    val rg1 = Group(x + trx + tlw / 2, y + lgy, tlw / 2, lgh)
    rg1.box = BoxType.NoBox
    rg1.color = Color.White
    val ra = harrow(tr.input2.x, rg1.y, tr.input2.w, lah, "Resized\nwidth")
    rg1.resizable(ra)
    rg1.end()

    rg.end()

    g.resizable(tr.group)
    g.end()
    g

  def main(args: Array[String]): Unit =
    val window = DoubleWindow(ww, wh, "resize-example4b")
    window.color = Color.White
    val rs = resizablesGroup(0, 0, ww, wh)
    window.end()
    window.resizable(rs)
    window.sizeRange(ww, wh)
    window.show()
    window.setSize(ww + 90, wh)
    App.run()
