// Ported from FLTK `examples/browser-simple.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/browser-simple.cxx
//   Copyright 2019 Greg Ercolano. Copyright 1998-2016 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkexamples

import fltk.*

/** FLTK examples/browser-simple.cxx: a Hold browser and a Multi browser with
  * preselected items; their callbacks print the picked/selected lines.
  */
object BrowserSimple:
  // Hold Browser's callback
  //    Invoked whenever an item clicked
  private def holdBrowserCallback(brow: HoldBrowser): Unit =
    val line = brow.value
    println(s"[hold browser] item $line picked: ${brow.text(line).getOrElse("")}")

  // Multi Browser's callback
  //    Invoked whenever an item(s) clicked/selected
  private def multiBrowserCallback(brow: MultiBrowser): Unit =
    // Multi browser can have many items selected, so print all selected
    for t <- 1 to brow.size do
      if brow.selected(t) then println(s"[multi browser] item $t selected: ${brow.text(t).getOrElse("")}")
    println()

  def main(args: Array[String]): Unit =
    App.setScheme(Scheme.Gtk)
    val win = DoubleWindow(250, 220, "Simple Browser")
    win.begin()
    // Create Hold Browser
    val hold = HoldBrowser(10, 10, win.w - 20, 80, "Hold")
    hold.setCallback(holdBrowserCallback) // callback for hold browser
    // Add some items
    Seq("One", "Two", "Three", "Four").foreach(hold.add)
    // Preselect first item "One"
    hold.select(1)

    // Create Multi Browser
    val multi = MultiBrowser(10, 120, win.w - 20, 80, "Multi")
    multi.setCallback(multiBrowserCallback) // callback for multi browser
    // Add some items
    Seq("Aaa", "Bbb", "Ccc", "Ddd").foreach(multi.add)
    // Preselect first two items "Aaa" and "Bbb"
    multi.select(1)
    multi.select(2)
    win.end()
    win.resizable(win)
    win.show()
    App.run()
