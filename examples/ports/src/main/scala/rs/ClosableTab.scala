// Ported from fltk-rs `fltk/examples/closable_tab.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/closable_tab.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/ports/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/closable_tab.rs: Tabs whose children ask for a close box
  * (trigger FL_WHEN_CLOSED) and remove themselves when it is clicked.
  *
  * FL_WHEN_CLOSED (16) is missing from cfltk's trigger enum, so it is built
  * with `CallbackTrigger(16)`. A tab closes only for the callback reason
  * `CallbackReason.Closed`, the click on its close box.
  *
  * Deviation: a closed tab is deleted (upstream only removes it from the
  * tabs, so it is never freed). In a callback the deletion is deferred, so
  * FLTK can still finish handling the click.
  */
object ClosableTab:
  val WhenClosed: CallbackTrigger = CallbackTrigger(16)

  def tabClose(g: Widget, reason: CallbackReason): Unit =
    if reason == CallbackReason.Closed then
      g.delete() // also takes it out of the tabs
      App.redraw()

  def main(args: Array[String]): Unit =
    val win = Window().withSize(800, 600)
    val row = fltk.Flex.defaultFill().row()
    val tabs = fltk.Tabs()
    tabs.tabAlign = Align.Right
    tabs.handleOverflow(TabsOverflow.Compress)
    val col1 = fltk.Flex().withLabel("\t\ttab1").column()
    col1.when = WhenClosed
    col1.setCallback(g => tabClose(g, App.callbackReason))
    col1.end()
    val col2 = fltk.Flex().withLabel("\t\ttab2").column()
    col2.when = WhenClosed
    col2.setCallback(g => tabClose(g, App.callbackReason))
    col2.end()
    tabs.end()
    tabs.autoLayout()
    row.end()
    win.end()
    win.show()
    App.run()
