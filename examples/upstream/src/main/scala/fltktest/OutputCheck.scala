package fltktest

import fltk.*
import harness.Find

/** Checks [[Output]] from outside: both outputs start with the input's
  * text, follow it, take the font and size the sliders pick, and are
  * read-only.
  */
object OutputCheck extends harness.Example:
  def source = harness.Source.fltk("test/output.cxx")
  def run(): Unit = _root_.fltktest.Output.main(Array.empty)

  override def selfTest(): Unit =
    val text  = Find.labelled[fltk.Output]("Fl_Output")
    val text2 = Find.labelled[MultilineOutput]("Fl_Multiline_Output")
    val input = Find.all[Input].head
    val fonts = Find.labelled[HorValueSlider]("Font")
    val sizes = Find.labelled[HorValueSlider]("Size")
    val start = "The quick brown fox\njumped over\nthe lazy dog."
    assert(input.value == start, s"input is '${input.value}'")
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
