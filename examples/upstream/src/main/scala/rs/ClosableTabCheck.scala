package rs

import fltk.*
import harness.Find

/** Checks [[ClosableTab]] from outside: the tabs ask for close boxes
  * (FL_WHEN_CLOSED), and a callback for another reason doesn't close a tab.
  */
object ClosableTabCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/closable_tab.rs")
  def run(): Unit = _root_.rs.ClosableTab.main(Array.empty)

  override def selfTest(): Unit =
    val tabs = Find.all[Tabs].head
    val col1 = Find.labelled[Flex]("\t\ttab1")
    val col2 = Find.labelled[Flex]("\t\ttab2")
    assert(col1.when.code == 16 && col2.when.code == 16, s"when ${col1.when.code}, ${col2.when.code}")
    assert(tabs.w == 800 && col1.y == 30, s"tabs w=${tabs.w}, tab y=${col1.y}")
    col1.doCallback() // reason Unknown: must not close
    assert(tabs.childCount == 2, "closed without the Closed reason")
    // Not checked: a click on tab1's close box removing it (Fl_Tabs finds the
    // box from the mouse position, and only it gives the Closed reason):
    // cfltk can't set event data.
