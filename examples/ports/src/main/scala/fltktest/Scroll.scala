// Ported from FLTK `test/scroll.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/scroll.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/scroll.cxx: an Fl_Scroll holding 80 coloured buttons and a
  * line drawing, with controls below for the scroll's box, its type()
  * (which scrollbars show, and when) and the side its scrollbars go on.
  */
object Scroll:
  /** Drawing: lines between 20 points on a circle, scaled to the widget. */
  def makeDrawing(x: Int, y: Int, w: Int, h: Int): CustomWidget =
    val d = CustomWidget(x, y, w, h)
    d.align = Align.Top
    d.box = BoxType.FlatBox
    d.color = Color.White
    d.draw({ d =>
      Draw.drawBox(d.box, d.x, d.y, d.w, d.h, d.color) // draw_box()
      Draw.withMatrix {
        Draw.translate(d.x + d.w / 2, d.y + d.h / 2)
        Draw.scale(d.w / 2, d.h / 2)
        Draw.setDrawColor(Color.Black)
        for i <- 0 until 20; j <- i + 1 until 20 do
          Draw.beginLine()
          Draw.vertex(math.cos(math.Pi * i / 10 + .1), math.sin(math.Pi * i / 10 + .1))
          Draw.vertex(math.cos(math.Pi * j / 10 + .1), math.sin(math.Pi * j / 10 + .1))
          Draw.endLine()
      }
    }, superDraw = false)
    d

  val choices = Seq(
    "0" -> ScrollType.None, "HORIZONTAL" -> ScrollType.Horizontal, "VERTICAL" -> ScrollType.Vertical,
    "BOTH" -> ScrollType.Both, "HORIZONTAL_ALWAYS" -> ScrollType.HorizontalAlways,
    "VERTICAL_ALWAYS" -> ScrollType.VerticalAlways, "BOTH_ALWAYS" -> ScrollType.BothAlways)

  val alignChoices = Seq(
    "left+top" -> (Align.Left | Align.Top), "left+bottom" -> (Align.Left | Align.Bottom),
    "right+top" -> (Align.Right | Align.Top), "right+bottom" -> (Align.Right | Align.Bottom))

  def main(args: Array[String]): Unit =
    val window = PlainWindow(5 * 75, 400, "")
    window.box = BoxType.NoBox
    val scroll = fltk.Scroll(0, 0, 5 * 75, 300)

    var n = 0
    for y <- 0 until 16; x <- 0 until 5 do
      val b = Button(x * 75, y * 25 + (if y >= 8 then 5 * 75 else 0), 75, 25)
      b.label = n.toString
      n += 1
      b.color = Color.byIndex(n)
      b.labelColor = Color.White
    makeDrawing(0, 8 * 25, 5 * 75, 5 * 75)
    scroll.end()
    window.resizable(scroll)

    val box = Frame(0, 300, 5 * 75, window.h - 300) // gray area below the scroll
    box.box = BoxType.FlatBox

    val but1 = LightButton(150, 310, 200, 25, "box")
    but1.setCallback { o =>
      scroll.box = if o.value then BoxType.DownFrame else BoxType.NoBox
      scroll.redraw()
    }

    val choice = Choice(150, 335, 200, 25, "type():")
    for (label, v) <- choices do
      choice.add(label) { _ =>
        scroll.scrollType = v
        scroll.redraw()
      }
    choice.value = 3

    val achoice = Choice(150, 360, 200, 25, "scrollbar.align():")
    for (label, v) <- alignChoices do
      achoice.add(label) { _ =>
        scroll.scrollbar.align = v
        scroll.redraw()
      }
    achoice.value = 3

    window.end()
    window.show()
    App.run()
