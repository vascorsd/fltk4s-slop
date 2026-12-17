// Ported from FLTK `test/output.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/output.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/output.cxx: an `Fl_Output` and an `Fl_Multiline_Output` that
  * mirror an input field as you type, with sliders for their font and size.
  */
object Output extends harness.Example:
  def source = harness.Source.fltk("test/output.cxx")

  private var text: fltk.Output       = null
  private var text2: MultilineOutput  = null
  private var input: Input            = null
  private var fonts: HorValueSlider   = null
  private var sizes: HorValueSlider   = null
  private var window: DoubleWindow    = null

  def fontCb(): Unit =
    text.textFont = Font(fonts.value.toInt)
    text.redraw()
    text2.textFont = Font(fonts.value.toInt)
    text2.redraw()

  def sizeCb(): Unit =
    text.textSize = sizes.value.toInt
    text.redraw()
    text2.textSize = sizes.value.toInt
    text2.redraw()

  def inputCb(): Unit =
    text.value = input.value
    text2.value = input.value

  def run(): Unit =
    window = DoubleWindow(400, 400, "output")
    input = Input(50, 375, 350, 25)
    input.value = "The quick brown fox\njumped over\nthe lazy dog." // static_value(): cfltk has value() only
    input.when = CallbackTrigger.Changed
    input.setCallback(_ => inputCb())

    sizes = HorValueSlider(50, 350, 350, 25, "Size")
    sizes.align = Align.Left
    sizes.setBounds(1, 64)
    sizes.setStep(1)
    sizes.value = 14
    sizes.setCallback(_ => sizeCb())

    fonts = HorValueSlider(50, 325, 350, 25, "Font")
    fonts.align = Align.Left
    fonts.setBounds(0, 15)
    fonts.setStep(1)
    fonts.value = 0
    fonts.setCallback(_ => fontCb())

    text2 = MultilineOutput(100, 150, 200, 100, "Fl_Multiline_Output")
    text2.value = input.value
    text2.align = Align.Bottom
    text2.tooltip = "This is an Fl_Multiline_Output widget."
    window.resizable(text2)

    text = fltk.Output(100, 90, 200, 30, "Fl_Output")
    text.value = input.value
    text.align = Align.Bottom
    text.tooltip = "This is an Fl_Output widget."
    window.end()
    window.show()
    App.run()

  override def selfTest(): Unit =
    val start = "The quick brown fox\njumped over\nthe lazy dog."
    assert(text.value == start && text2.value == start, "outputs don't start with the input's text")
    input.value = "hello\nworld"
    input.doCallback()
    assert(text.value == "hello\nworld" && text2.value == "hello\nworld", s"output is '${text.value}'")
    fonts.value = 4
    fonts.doCallback()
    assert(text.textFont == Font.Courier && text2.textFont == Font.Courier)
    sizes.value = 30
    sizes.doCallback()
    assert(text.textSize == 30 && text2.textSize == 30)
    assert(text.readonly && text2.readonly, "outputs are read-only")
