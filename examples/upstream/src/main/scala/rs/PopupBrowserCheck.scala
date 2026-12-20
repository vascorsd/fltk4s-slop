package rs

import fltk.*
import harness.Find

/** Checks [[PopupBrowser]] from outside: six lines in tab-separated columns
  * with `@` formatting, the 2nd selected, and a callback that isn't a right
  * click pops up nothing.
  */
object PopupBrowserCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/popup_browser.rs")
  def run(): Unit = _root_.rs.PopupBrowser.main(Array.empty)

  override def selfTest(): Unit =
    val b = Find.all[HoldBrowser].head
    assert(b.size == 6, s"size ${b.size}")
    assert(b.value == 2 && b.selected(2), s"value ${b.value}")
    assert(b.columnWidths == Seq(50, 50, 50, 70, 70, 40, 40, 70, 70, 50), s"widths ${b.columnWidths}")
    assert(b.columnChar == '\t' && b.formatChar == '@')
    assert(b.selectedText.exists(_.startsWith("root\t2888")), s"selected ${b.selectedText}")
    // not a right click: no popup (a popup prints what was chosen, even nothing)
    val out = java.io.ByteArrayOutputStream()
    Console.withOut(out)(b.doCallback())
    assert(out.size == 0, s"printed '$out'")
