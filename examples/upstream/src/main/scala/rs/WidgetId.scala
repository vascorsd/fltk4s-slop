// Ported from fltk-rs `fltk/examples/widget_id.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/widget_id.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/widget_id.rs: find widgets by id (`withId` /
  * `App.widgetFromId`) and keep app state in a `GlobalState`.
  */
object WidgetId extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/widget_id.rs")

  final class Counter(var count: Int)

  extension [W <: Widget](w: W)
    /** Rust's `OnTrigger::on_trigger`: set the callback and return the widget. */
    def onTrigger(cb: W => Unit): W = { w.setCallback(cb); w }

  private def incrementBy(step: Int): Unit =
    val frame = App.widgetFromId[Frame]("my_frame").get
    val count = GlobalState.get[Counter].withValue { c => c.count += step; c.count }
    frame.label = count.toString

  private def increment(w: Widget): Unit = incrementBy(1)

  private var plus: Button  = null
  private var minus: Button = null

  def run(): Unit =
    GlobalState(new Counter(0))
    App.setScheme(Scheme.Gtk)
    val wind = Window().withSize(160, 200).withLabel("Counter")
    val col = Flex.defaultFill().column()
    plus = Button().withLabel("+").onTrigger(increment)
    Frame().withLabel("0").withId("my_frame")
    minus = Button().withLabel("-").onTrigger(_ => incrementBy(-1))
    col.end()
    wind.makeResizable(true)
    wind.end()
    wind.show()
    App.run()

  override def selfTest(): Unit =
    plus.doCallback(); plus.doCallback(); plus.doCallback(); minus.doCallback()
    assert(GlobalState.get[Counter].get.count == 2)
    assert(App.widgetFromId[Frame]("my_frame").map(_.label) == Some("2"))
    assert(App.widgetFromId[Button]("my_frame").isEmpty, "wrong type must give None")
    assert(App.widgetFromId[Frame]("nope").isEmpty)
