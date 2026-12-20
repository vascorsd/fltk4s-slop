package rs

import fltk.*
import harness.Find

/** Checks [[WidgetId]] from outside: "+" and "-" update the count kept in
  * the GlobalState and the frame found by its id, and `widgetFromId` gives
  * None for the wrong type or an unknown id.
  */
object WidgetIdCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/widget_id.rs")
  def run(): Unit = _root_.rs.WidgetId.main(Array.empty)

  override def selfTest(): Unit =
    val plus  = Find.labelled[Button]("+")
    val minus = Find.labelled[Button]("-")
    plus.doCallback(); plus.doCallback(); plus.doCallback(); minus.doCallback()
    assert(GlobalState.get[_root_.rs.WidgetId.Counter].get.count == 2)
    assert(App.widgetFromId[Frame]("my_frame").map(_.label) == Some("2"))
    assert(Find.all[Frame].map(_.label) == List("2"), s"frames ${Find.all[Frame].map(_.label)}")
    assert(App.widgetFromId[Button]("my_frame").isEmpty, "wrong type must give None")
    assert(App.widgetFromId[Frame]("nope").isEmpty)
