// Ported from fltk-rs `fltk/examples/charts.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/charts.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/charts.rs: a pie chart whose type a Choice switches.
  */
object Charts extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/charts.rs")

  private var chart: Chart   = null
  private var choice: Choice = null

  def run(): Unit =
    App.setScheme(Scheme.Gtk)
    val win = Window(100, 100, 800, 600, "Charts")
    chart = Chart().sizeOfParent()
    chart.chartType = ChartType.Pie
    chart.setBounds(0.0, 100.0)
    chart.textSize = 18
    chart.add(88.4, "Rust", Color.fromHex(0xcc9c59))
    chart.add(8.4, "C++", Color.Red)
    chart.add(3.2, "C", Color.Black)
    chart.color = Color.White
    choice = Choice(300, 5, 200, 40, "Chart type")
    choice.addChoice("Bar | HorzBar | Line | Fill | Spike | Pie | SpecialPie")
    choice.value = 5
    choice.color = Color.White
    win.end()
    win.show()

    choice.setCallback { c =>
      chart.chartType = ChartType(c.value)
      chart.redraw()
    }
    App.run()

  override def selfTest(): Unit =
    assert(chart.size == 3 && chart.w == 800 && chart.h == 600, s"chart ${chart.size} ${chart.w}x${chart.h}")
    assert(chart.bounds == (0.0, 100.0), s"bounds ${chart.bounds}")
    choice.value = 2
    choice.doCallback()
    assert(chart.chartType == ChartType.Line, s"type ${chart.chartType.code}")
