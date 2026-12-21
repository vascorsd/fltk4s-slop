// Ported from FLTK `test/rotated_text.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/rotated_text.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/rotated_text.cxx: a box drawing a text at an angle, with
  * sliders for the angle, size and font, toggles for left/right alignment
  * and clipping, a choice of label type (normal, shadow, engraved,
  * embossed, drawn as offset copies of the text) and an input for the text.
  *
  * Deviation: the C++ widget's `draw()` calls `draw_box()`, draws the
  * rotated text, then `draw_label()`; `draw_label()` is protected and not
  * in cfltk, so the box is a Frame whose own draw (box, then label) runs
  * first and the rotated text is drawn over it.
  */
object RotatedText:
  var leftb, rightb, clipb: ToggleButton = null
  var input: Input = null
  var fonts, sizes, angles: HorValueSlider = null
  var window: DoubleWindow = null

  /** `Rotated_Label_Box`: code taken from fl_engraved_label.cxx. */
  final class RotatedLabelBox(x: Int, y: Int, w: Int, h: Int, l: String):
    val box = Frame(x, y, w, h, l)
    var rtAngle = 0
    var rtText: String = input.value
    var rtAlign: Align = Align(0)

    box.draw { b =>
      // draw_box() and draw_label() ran already (see above)
      Draw.setFont(b.labelFont, b.labelSize)
      Draw.setDrawColor(b.labelColor)
      var dx = 0
      var dy = 0

      if (rtAlign.code & Align.Clip.code) != 0 then Draw.pushClip(b.x, b.y, b.w, b.h)
      else Draw.pushNoClip()
      dx = Draw.measure(rtText)._1
      if (rtAlign.code & Align.Left.code) != 0 then
        dx = 0; dy = 0
      else if (rtAlign.code & Align.Right.code) != 0 then
        dy = (-math.sin(math.Pi * (rtAngle + 180).toDouble / 180.0) * dx.toDouble).toInt
        dx = (math.cos(math.Pi * (rtAngle + 180).toDouble / 180.0) * dx.toDouble).toInt
      else
        dy = (math.sin(math.Pi * rtAngle.toDouble / 180.0) * dx.toDouble).toInt
        dx = (-math.cos(math.Pi * rtAngle.toDouble / 180.0) * dx.toDouble).toInt
        dx /= 2; dy /= 2
      val (cx, cy) = (b.x + b.w / 2 + dx, b.y + b.h / 2 + dy)
      b.labelType match
        case LabelType.Shadow   => shadowLabel(b, cx, cy)
        case LabelType.Engraved => engravedLabel(b, cx, cy)
        case LabelType.Embossed => embossedLabel(b, cx, cy)
        case _                  => Draw.drawTextAngled(rtAngle, rtText, cx, cy)
      Draw.popClip()
    }

    def innards(b: Frame, x: Int, y: Int, data: Seq[(Int, Int, Color)]): Unit =
      for ((ox, oy, c), i) <- data.zipWithIndex do
        Draw.setDrawColor(if i < data.size - 1 then c else b.labelColor)
        Draw.drawTextAngled(rtAngle, rtText, x + ox, y + oy)

    def shadowLabel(b: Frame, x: Int, y: Int): Unit =
      innards(b, x, y, Seq((2, 2, Color.Dark3), (0, 0, Color(0))))

    def engravedLabel(b: Frame, x: Int, y: Int): Unit =
      innards(b, x, y, Seq(
        (1, 0, Color.Light3), (1, 1, Color.Light3), (0, 1, Color.Light3),
        (-1, 0, Color.Dark3), (-1, -1, Color.Dark3), (0, -1, Color.Dark3),
        (0, 0, Color(0))))

    def embossedLabel(b: Frame, x: Int, y: Int): Unit =
      innards(b, x, y, Seq(
        (-1, 0, Color.Light3), (-1, -1, Color.Light3), (0, -1, Color.Light3),
        (1, 0, Color.Dark3), (1, 1, Color.Dark3), (0, 1, Color.Dark3),
        (0, 0, Color(0))))

  var text: RotatedLabelBox = null

  def buttonCb(): Unit =
    var i = 0
    if leftb.value then i |= Align.Left.code
    if rightb.value then i |= Align.Right.code
    if clipb.value then i |= Align.Clip.code
    text.rtAlign = Align(i)
    window.redraw()

  def fontCb(): Unit = { text.box.labelFont = Font(fonts.value.toInt); window.redraw() }
  def sizeCb(): Unit = { text.box.labelSize = sizes.value.toInt; window.redraw() }
  def angleCb(): Unit = { text.rtAngle = angles.value.toInt; window.redraw() }
  def inputCb(): Unit = { text.rtText = input.value; window.redraw() }
  def labelTypeCb(t: LabelType): Unit = { text.box.labelType = t; window.redraw() }

  def main(args: Array[String]): Unit =
    window = DoubleWindow(400, 425, "")

    angles = HorValueSlider(50, 400, 350, 25, "Angle:")
    angles.align = Align.Left
    angles.setBounds(-360, 360)
    angles.step = 1
    angles.value = 0
    angles.setCallback(_ => angleCb())

    input = Input(50, 375, 350, 25, "")
    input.value = "Rotate Me!!!" // static_value
    input.when = CallbackTrigger.Changed
    input.setCallback(_ => inputCb())

    sizes = HorValueSlider(50, 350, 350, 25, "Size:")
    sizes.align = Align.Left
    sizes.setBounds(1, 64)
    sizes.step = 1
    sizes.value = 14
    sizes.setCallback(_ => sizeCb())

    fonts = HorValueSlider(50, 325, 350, 25, "Font:")
    fonts.align = Align.Left
    fonts.setBounds(0, 15)
    fonts.step = 1
    fonts.value = 0
    fonts.setCallback(_ => fontCb())

    val g = Group(50, 300, 350, 25, "")
    leftb = ToggleButton(50, 300, 50, 25, "left")
    leftb.setCallback(_ => buttonCb())
    rightb = ToggleButton(100, 300, 50, 25, "right")
    rightb.setCallback(_ => buttonCb())
    clipb = ToggleButton(350, 300, 50, 25, "clip")
    clipb.setCallback(_ => buttonCb())
    g.resizable(rightb)
    g.end()

    val c = Choice(50, 275, 200, 25, "")
    c.add("FL_NORMAL_LABEL")(_ => labelTypeCb(LabelType.Normal))
    c.add("FL_SHADOW_LABEL")(_ => labelTypeCb(LabelType.Shadow))
    c.add("FL_ENGRAVED_LABEL")(_ => labelTypeCb(LabelType.Engraved))
    c.add("FL_EMBOSSED_LABEL")(_ => labelTypeCb(LabelType.Embossed))

    text = RotatedLabelBox(100, 75, 200, 100, "Widget with rotated text")
    text.box.box = BoxType.EngravedBox // FL_FRAME_BOX (FL/Enumerations.H)
    text.box.align = Align.Bottom
    window.resizable(text.box)
    window.end()
    window.show()
    App.run()
