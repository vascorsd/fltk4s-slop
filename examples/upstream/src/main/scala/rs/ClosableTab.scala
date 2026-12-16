package rs

import fltk.*

/** fltk-rs examples/closable_tab.rs: Tabs whose children ask for a close box
  * (trigger FL_WHEN_CLOSED) and remove themselves when it is clicked.
  *
  * FL_WHEN_CLOSED (16) is missing from cfltk's trigger enum, so it is built
  * with `CallbackTrigger(16)`. The callback reason can't be faked from code,
  * so the close logic takes the reason as a parameter and selfTest calls it
  * with `CallbackReason.Closed` directly.
  */
object ClosableTab extends harness.Example:
  def source = "fltk-rs/fltk/examples/closable_tab.rs"

  val WhenClosed: CallbackTrigger = CallbackTrigger(16)

  def tabClose(g: Widget, reason: CallbackReason): Unit =
    if reason == CallbackReason.Closed then
      g.parent.foreach(_.remove(g))
      App.redraw()

  private var tabs: fltk.Tabs = null
  private var col1: fltk.Flex = null
  private var col2: fltk.Flex = null

  def run(): Unit =
    val win = Window().withSize(800, 600)
    val row = fltk.Flex.defaultFill().row()
    tabs = fltk.Tabs()
    tabs.tabAlign = Align.Right
    tabs.handleOverflow(TabsOverflow.Compress)
    col1 = fltk.Flex().withLabel("\t\ttab1").column()
    col1.when = WhenClosed
    col1.setCallback(g => tabClose(g, App.callbackReason))
    col1.end()
    col2 = fltk.Flex().withLabel("\t\ttab2").column()
    col2.when = WhenClosed
    col2.setCallback(g => tabClose(g, App.callbackReason))
    col2.end()
    tabs.end()
    tabs.autoLayout()
    row.end()
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    assert(col1.when.code == 16)
    assert(tabs.w == 800 && col1.y == 30, s"tabs w=${tabs.w}, tab y=${col1.y}")
    col1.doCallback() // reason Unknown: must not close
    assert(tabs.childCount == 2, "closed without the Closed reason")
    tabClose(col1, CallbackReason.Closed)
    assert(tabs.childCount == 1 && tabs.child(0).contains(col2), "tab1 not removed")
