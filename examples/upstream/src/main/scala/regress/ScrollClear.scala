package regress

import fltk.*

/** Regression: `Fl_Scroll` keeps its two scrollbars as its last children.
  * Removing "all children" by index removed them too (go-fltk #105), after
  * which the scroll crashes or never scrolls again. `clear()` (FLTK's
  * `Fl_Scroll::clear`) and `contents` must leave the scrollbars alone.
  */
object ScrollClear extends harness.Example:
  def source = "regression: go-fltk #105, moonfltk group.cc:45-62, research report 'Fl_Scroll clear'"

  private var scroll: Scroll = null

  def run(): Unit =
    val win = Window(300, 300, "scroll clear")
    scroll = Scroll(10, 10, 280, 280)
    for i <- 0 until 10 do Button(20, 20 + i * 100, 200, 40, s"b$i")
    scroll.end()
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    val vbar = scroll.scrollbar
    val hbar = scroll.hscrollbar
    assert(scroll.contents.size == 10 && scroll.childCount == 12, s"${scroll.contents.size}/${scroll.childCount}")
    scroll.clear()
    assert(scroll.contents.isEmpty, s"${scroll.contents.size} left after clear")
    assert(scroll.childCount == 2, s"childCount ${scroll.childCount}: scrollbars were removed")
    assert(scroll.scrollbar == vbar && scroll.hscrollbar == hbar, "scrollbars replaced")
    // Still a working scroll: new content scrolls.
    scroll.begin()
    for i <- 0 until 10 do Button(20, 20 + i * 100, 200, 40, s"n$i")
    scroll.end()
    scroll.scrollTo(0, 300)
    assert(scroll.yposition == 300, s"yposition ${scroll.yposition}")
    assert(scroll.contents.size == 10 && scroll.contents.head.label == "n0")
