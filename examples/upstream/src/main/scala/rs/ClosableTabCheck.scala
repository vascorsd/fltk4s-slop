package rs

import fltk.*
import harness.Find

/** Checks [[ClosableTab]] from outside: a callback for another reason
  * doesn't close a tab; a click on tab1's close box removes it.
  */
object ClosableTabCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/closable_tab.rs")
  def run(): Unit = _root_.rs.ClosableTab.main(Array.empty)

  override def selfTest(): Unit =
    val tabs = Find.all[Tabs].head
    val col1 = Find.labelled[Flex]("\t\ttab1")
    val col2 = Find.labelled[Flex]("\t\ttab2")
    assert(col1.when.code == 16, s"when ${col1.when.code}")
    assert(tabs.w == 800 && col1.y == 30, s"tabs w=${tabs.w}, tab y=${col1.y}")
    col1.doCallback() // reason Unknown: must not close
    assert(tabs.childCount == 2, "closed without the Closed reason")
    // The close box is the left (labelsize + 12) / 2 px of the tab, after the
    // tabs' box border (Fl_Tabs::hit_close). The click also focuses the tabs
    // (Fl_Tabs::take_focus): put the focus back for the screenshot.
    val focused = App.focus
    Find.click(tabs, tabs.x + 8, tabs.y + 15)
    focused.foreach(App.setFocus)
    assert(tabs.childCount == 1 && tabs.child(0).contains(col2), "tab1 not removed")
