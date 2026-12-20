package rs

import fltk.*
import harness.Find

/** Checks [[Charts]] from outside: three values fill the window, and the
  * Choice switches the chart's type.
  */
object ChartsCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/charts.rs")
  def run(): Unit = _root_.rs.Charts.main(Array.empty)

  override def selfTest(): Unit =
    val chart  = Find.all[Chart].head
    val choice = Find.labelled[Choice]("Chart type")
    assert(chart.size == 3 && chart.w == 800 && chart.h == 600, s"chart ${chart.size} ${chart.w}x${chart.h}")
    assert(chart.bounds == (0.0, 100.0), s"bounds ${chart.bounds}")
    choice.value = 2
    choice.doCallback()
    assert(chart.chartType == ChartType.Line, s"type ${chart.chartType.code}")
