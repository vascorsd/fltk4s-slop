package rs

import fltk.*
import scala.scalanative.unsafe.*

/** fltk-rs examples/charts.rs: a pie chart whose type a Choice switches.
  * (The Choice's items and value go through the raw ops layer; menu wrappers
  * belong to another module.)
  */
object Charts extends harness.Example:
  def source = "fltk-rs/fltk/examples/charts.rs"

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
    Zone(fltk.ops.Fl_Choice.add_choice(choice.raw, c"Bar | HorzBar | Line | Fill | Spike | Pie | SpecialPie"))
    fltk.ops.Fl_Choice.set_value(choice.raw, 5)
    choice.color = Color.White
    win.end()
    win.show()

    choice.setCallback { c =>
      chart.chartType = ChartType(fltk.ops.Fl_Choice.value(c.raw))
      chart.redraw()
    }
    App.run()

  override def selfTest(): Unit =
    assert(chart.size == 3 && chart.w == 800 && chart.h == 600, s"chart ${chart.size} ${chart.w}x${chart.h}")
    assert(chart.bounds == (0.0, 100.0), s"bounds ${chart.bounds}")
    fltk.ops.Fl_Choice.set_value(choice.raw, 2)
    choice.doCallback()
    assert(chart.chartType == ChartType.Line, s"type ${chart.chartType.code}")
