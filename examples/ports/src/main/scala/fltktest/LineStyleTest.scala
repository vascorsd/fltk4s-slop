// Ported from FLTK `test/line_style.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/line_style.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/line_style.cxx: a window drawing a rectangle and a polyline
  * with the colour, line style, cap, join, width, offset and dash lengths
  * picked with the sliders and choices next to it. (`LineStyleTest`: fltk
  * has a `LineStyle`.)
  */
object LineStyleTest:
  // What the C++ keeps in each menu item's argument, by index.
  val styles = Vector("FL_SOLID" -> LineStyle.Solid, "FL_DASH" -> LineStyle.Dash, "FL_DOT" -> LineStyle.Dot,
    "FL_DASHDOT" -> LineStyle.DashDot, "FL_DASHDOTDOT" -> LineStyle.DashDotDot)
  val caps = Vector("default" -> LineStyle(0), "FL_CAP_FLAT" -> LineStyle.CapFlat,
    "FL_CAP_ROUND" -> LineStyle.CapRound, "FL_CAP_SQUARE" -> LineStyle.CapSquare)
  val joins = Vector("default" -> LineStyle(0), "FL_JOIN_MITER" -> LineStyle.JoinMiter,
    "FL_JOIN_ROUND" -> LineStyle.JoinRound, "FL_JOIN_BEVEL" -> LineStyle.JoinBevel)

  var form: DoubleWindow = null
  var test: DoubleWindow = null
  val sliders = new Array[ValuatorExt & Widget](9)
  val choice  = new Array[Choice](3)
  var drawLine: CheckButton = null

  /** The dash lengths as FLTK reads its `char[5]`: up to the first 0. An odd
    * count is passed to FLTK in C++; `Draw.setLineStyle` takes (dash, gap)
    * pairs, so a last odd length is left out.
    */
  def dashes: Seq[Int] =
    val ds = (5 to 8).map(i => sliders(i).value.toInt).takeWhile(_ != 0)
    if ds.size % 2 == 1 then ds.dropRight(1) else ds

  def testBoxDraw(w: DoubleWindow): Unit =
    Draw.setDrawRgbColor(sliders(0).value.toInt, sliders(1).value.toInt, sliders(2).value.toInt)
    val style = styles(choice(0).value)._2 | caps(choice(1).value)._2 | joins(choice(2).value)._2
    Draw.setLineStyle(style, sliders(3).value.toInt, dashes) // width

    // draw the defined rect and vertices first, then the additional
    // one-pixel line, if enabled; sliders(4) = x/y coordinate translation
    for _ <- 0 until (if drawLine.value then 2 else 1) do
      val move = sliders(4).value.toInt
      Draw.rect(move, move, w.w - 20, w.h - 20)
      Draw.beginLine()
      Draw.vertex(move + 25, move + 25)
      Draw.vertex(w.w - 45 + move, w.h - 45 + move)
      Draw.vertex(w.w - 50 + move, move + 25)
      Draw.vertex(move + 25, w.h / 2 - 10 + move)
      Draw.endLine()
      // you must reset the line type when done:
      Draw.setLineStyle(LineStyle.Solid)
      Draw.setDrawColor(Color.Black)

  def makeform(): Unit =
    form = DoubleWindow(500, 250, "fl_line_style() test")
    def valueSlider(y: Int, label: String, lo: Double, hi: Double) =
      val s = ValueSlider(280, y, 180, 20, label)
      s.setBounds(lo, hi)
      s
    sliders(0) = valueSlider(10, "R", 0, 255)
    sliders(1) = valueSlider(30, "G", 0, 255)
    sliders(2) = valueSlider(50, "B", 0, 255)
    for (i, (label, items)) <- List((0, ("Style", styles)), (1, ("Cap", caps)), (2, ("Join", joins))) do
      choice(i) = Choice(280, 70 + 20 * i, 180, 20, label)
      items.foreach((name, _) => choice(i).addItem(name))
    sliders(3) = valueSlider(130, "Width", 0, 20)
    sliders(4) = valueSlider(150, "Move", -10, 20)
    drawLine = CheckButton(280, 170, 20, 20, "&Line")
    drawLine.align = Align.Left
    Frame(305, 170, 160, 20, "add a 1-pixel black line")
    for (i, x) <- (5 to 8).zip(List(200, 270, 340, 410)) do
      val s = Slider(x, 210, 70, 20, if i == 5 then "Dash" else "")
      s.setBounds(0, 40)
      sliders(i) = s
    sliders(5).align = Align.TopLeft
    for i <- 0 until 9 do
      sliders(i).typeCode = SliderType.Horizontal.code
      if i < 5 then sliders(i).align = Align.Left
      sliders(i).setCallback(_ => test.redraw())
      sliders(i).step = 1
    sliders(0).value = 255 // R
    sliders(1).value = 100 // G
    sliders(2).value = 100 // B
    sliders(4).value = 10  // move line coordinates
    drawLine.value = false
    drawLine.setCallback(_ => test.redraw())
    for i <- 0 until 3 do
      choice(i).value = 0
      choice(i).setCallback(_ => test.redraw())
    test = DoubleWindow(0, 0, 200, 200, "")
    test.draw(testBoxDraw, superDraw = true, superFirst = true)
    test.end()
    form.resizable(test)
    form.end()

  def main(args: Array[String]): Unit =
    makeform()
    form.show()
    App.run()
