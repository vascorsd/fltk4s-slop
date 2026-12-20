// Ported from FLTK `test/resize-example3c.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resize-example3c.cxx
//   Copyright 1998-2020 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

import ResizeArrows.{harrow, varrow}

/** FLTK test/resize-example3c.cxx, from the "How does resizing work?"
  * article: an "Out of Memory" dialog (icon, message, button) four times,
  * at its original size and resized three ways. The message is the
  * resizable, and the button now sits in an invisible group under the
  * message whose resizable is an "R" box left of the button: the "R" box
  * stretches, the button keeps its size.
  */
object ResizeExample3c:
  // resize dialog and arrow dimensions
  val (tlx, trx, tgx, tlw, tgw, taw) = (35, 270, 470, 200, 120, 35)
  val (tly, bly, lgy, tlh, lgh, lah) = (35, 160, 250, 90, 90, 35)
  // window dimensions
  val (ww, wh) = (590, 340)

  final class ResizeDialog(val group: Group, val icon: Frame, val message: Frame, val button: Button)

  def resizeDialog(x: Int, y: Int, w: Int, h: Int, t: String): ResizeDialog =
    val g = Group(x, y, w, h, t)
    g.align = Align.TopLeft
    g.box = BoxType.UpBox
    val icon = Frame(x + 10, y + 10, 30, 30, "!")
    icon.box = BoxType.DownBox
    val message = Frame(x + 50, y + 10, 140, 30, "Out of Memory")
    message.box = BoxType.DownBox
    message.color = Color.Yellow

    val group = Group(x + 50, y + 50, 140, 30)
    val b     = Frame(x + 50, y + 50, 90, 30, "R")
    b.box = BoxType.UpBox
    // b.color = Color.Yellow
    val button = Button(x + 140, y + 50, 50, 30, "Darn!")
    group.resizable(b)
    group.end()

    g.end()
    g.resizable(message)
    ResizeDialog(g, icon, message, button)

  def resizablesGroup(x: Int, y: Int, w: Int, h: Int): Group =
    val g = Group(x, y, w, h)
    g.box = BoxType.UpBox
    g.color = Color.White

    val tl = resizeDialog(x + tlx, y + tly, tlw, tlh, "Original Size")
    tl.group.makeResizable(false)
    val tr = resizeDialog(x + trx, y + tly, tlw, tlh, "Horizontally Resized")
    val bl = resizeDialog(x + tlx, y + bly, tlw, tlh, "Vertically Resized")
    val br = resizeDialog(x + trx, y + bly, tlw, tlh, "Horizontally and Vertically Resized")

    def arrowGroup(gx: Int, gy: Int, gw: Int, gh: Int)(arrow: Group => Frame): Frame =
      val ag = Group(gx, gy, gw, gh)
      ag.box = BoxType.NoBox
      ag.color = Color.White
      val a = arrow(ag)
      ag.resizable(a)
      ag.end()
      a
    var lgY = 0
    arrowGroup(x + tlx, y + lgy, tlw, lgh) { lg => lgY = lg.y; harrow(bl.message.x, lg.y, bl.message.w, lah, "Initial\nwidth") }
    arrowGroup(x + trx, y + lgy, tlw, lgh)(_ => harrow(br.message.x, lgY, bl.message.w, lah, "Resized\nwidth"))
    arrowGroup(x + tgx, y + tly, tgw, tlh)(tg => varrow(tg.x, tr.message.y, taw, tr.message.h, "Initial\nheight"))
    arrowGroup(x + tgx, y + bly, tgw, tlh)(bg => varrow(bg.x, br.message.y, taw, br.message.h, "Resized\nheight"))

    g.resizable(br.group)
    g.end()
    g

  def main(args: Array[String]): Unit =
    val window = DoubleWindow(ww, wh, "resize-example3c")
    window.color = Color.White
    val rs = resizablesGroup(0, 0, ww, wh)
    window.end()
    window.resizable(rs)
    window.sizeRange(ww, wh)
    window.show()
    window.setSize(ww + 50, wh + 35)
    App.visibleFocus = false // suppress focus box
    App.run()
