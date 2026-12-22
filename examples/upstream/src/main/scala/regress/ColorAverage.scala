package regress

import fltk.*

/** `Color.average` is FLTK's `fl_color_average`, which truncates each
  * channel: red and blue half and half are (127, 0, 127). It used to be
  * computed in Scala with rounding, (128, 0, 128), one off from what FLTK's
  * own drawing (and fltk-rs's `color_average`) gives. Found porting
  * test/sudoku.cxx, whose cells blend the selection color this way.
  */
object ColorAverage extends harness.Example:
  def source = harness.Source.regression(
    "Color.average truncates as fl_color_average does",
    harness.Ref("FLTK fl_color_average", harness.Project.Fltk.url("src/fl_color.cxx#L146-L161")),
    harness.Ref("cfltk Fl_color_average", harness.Project.Cfltk.url("include/cfltk/cfl.h#L337")),
  )

  def run(): Unit =
    val win = Window(120, 60, "color average")
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    val rb = Color.average(Color.rgb(255, 0, 0), Color.rgb(0, 0, 255), 0.5).toRgb
    assert(rb == (127, 0, 127), s"red and blue: $rb")
    // indexed colors are looked up in the colormap: FL_RED is 255, 0, 0 and FL_BLUE 0, 0, 255
    val idx = Color.average(Color(1), Color(4), 0.5).toRgb
    assert(idx == (127, 0, 127), s"FL_RED and FL_BLUE: $idx")
    // 1 * 0.5 truncates to 0: black (FLTK returns FL_BLACK for 0, 0, 0)
    val dark = Color.average(Color.rgb(1, 1, 1), Color.rgb(0, 0, 0), 0.5)
    assert(dark.toRgb == (0, 0, 0), s"dark: ${dark.toRgb}")
    // weights at the ends give the colors themselves
    assert(Color.average(Color.rgb(10, 20, 30), Color.rgb(200, 100, 50), 1.0).toRgb == (10, 20, 30), "weight 1")
    assert(Color.average(Color.rgb(10, 20, 30), Color.rgb(200, 100, 50), 0.0).toRgb == (200, 100, 50), "weight 0")
