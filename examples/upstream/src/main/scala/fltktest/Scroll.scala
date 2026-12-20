// Ported from FLTK `test/scroll.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/scroll.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/scroll.cxx: an Fl_Scroll holding 80 coloured buttons and a
  * line drawing, with controls below for the scroll's box, its type()
  * (which scrollbars show, and when) and the side its scrollbars go on.
  */
object Scroll extends harness.Example:
  def source = harness.Source.fltk("test/scroll.cxx")

  var thescroll: fltk.Scroll = null
  var drawing: CustomWidget  = null
  var but1: LightButton      = null
  var choice: Choice         = null
  var achoice: Choice        = null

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

  def boxCb(o: LightButton): Unit =
    thescroll.box = if o.value then BoxType.DownFrame else BoxType.NoBox
    thescroll.redraw()

  def typeCb(v: ScrollType): Unit =
    thescroll.scrollType = v
    thescroll.redraw()

  val choices = Seq(
    "0" -> ScrollType.None, "HORIZONTAL" -> ScrollType.Horizontal, "VERTICAL" -> ScrollType.Vertical,
    "BOTH" -> ScrollType.Both, "HORIZONTAL_ALWAYS" -> ScrollType.HorizontalAlways,
    "VERTICAL_ALWAYS" -> ScrollType.VerticalAlways, "BOTH_ALWAYS" -> ScrollType.BothAlways)

  def alignCb(v: Align): Unit =
    thescroll.scrollbar.align = v
    thescroll.redraw()

  val alignChoices = Seq(
    "left+top" -> (Align.Left | Align.Top), "left+bottom" -> (Align.Left | Align.Bottom),
    "right+top" -> (Align.Right | Align.Top), "right+bottom" -> (Align.Right | Align.Bottom))

  def run(): Unit =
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
    drawing = makeDrawing(0, 8 * 25, 5 * 75, 5 * 75)
    scroll.end()
    window.resizable(scroll)

    val box = Frame(0, 300, 5 * 75, window.h - 300) // gray area below the scroll
    box.box = BoxType.FlatBox

    but1 = LightButton(150, 310, 200, 25, "box")
    but1.setCallback(boxCb)

    choice = Choice(150, 335, 200, 25, "type():")
    for (label, v) <- choices do choice.add(label)(_ => typeCb(v))
    choice.value = 3

    achoice = Choice(150, 360, 200, 25, "scrollbar.align():")
    for (label, v) <- alignChoices do achoice.add(label)(_ => alignCb(v))
    achoice.value = 3

    thescroll = scroll

    window.end()
    window.show()
    App.run()

  /** Picks item `i` of a Choice as the user would, and lets the scroll lay out. */
  private def pick(c: Choice, i: Int): Unit =
    c.value = i
    c.at(i).get.doCallback(c)
    thescroll.window.foreach(_.redraw())
    App.flush()

  override def selfTest(): Unit =
    val s  = thescroll
    val vs = s.scrollbar
    val hs = s.hscrollbar
    val sb = s.scrollbarSize match { case 0 => App.scrollbarSize; case z => z }
    assert(s.contents.size == 81 && s.scrollType == ScrollType.Both, s"${s.contents.size} children, type ${s.scrollType}")
    assert(choice.choice.contains("BOTH") && achoice.choice.contains("right+bottom"), s"${choice.choice} ${achoice.choice}")
    // the contents are taller than the scroll, so the vertical scrollbar
    // shows (on the right); it narrows the view below the contents' width,
    // so the horizontal one shows too (at the bottom)
    App.flush()
    assert(vs.visible && hs.visible && vs.x == s.x + s.w - sb && hs.y == s.y + s.h - sb,
      s"v ${vs.visible} at x ${vs.x}, h ${hs.visible} at y ${hs.y}")

    s.scrollTo(0, 100)
    val b0 = s.contents.head
    assert(s.yposition == 100 && b0.label == "0" && b0.y == -100, s"y ${s.yposition}, button 0 at ${b0.y}")

    pick(choice, 6) // BOTH_ALWAYS
    assert(s.scrollType == ScrollType.BothAlways && vs.visible && hs.visible, s"type ${s.scrollType}, h ${hs.visible}")
    assert(hs.y == s.y + s.h - sb, s"horizontal scrollbar at y ${hs.y}")
    pick(achoice, 0) // left+top
    assert(vs.x == s.x && hs.y == s.y, s"scrollbars at x ${vs.x}, y ${hs.y}")
    pick(choice, 0) // no scrollbars
    assert(!vs.visible && !hs.visible, "scrollbars shown with type 0")
    pick(choice, 2) // VERTICAL
    pick(achoice, 3)
    assert(vs.visible && !hs.visible && vs.x == s.x + s.w - sb, s"v ${vs.visible} at ${vs.x}, h ${hs.visible}")

    but1.value = true; but1.doCallback()
    assert(s.box == BoxType.DownFrame, s"box ${s.box}")
    but1.value = false; but1.doCallback()
    assert(s.box == BoxType.NoBox, s"box ${s.box}")
