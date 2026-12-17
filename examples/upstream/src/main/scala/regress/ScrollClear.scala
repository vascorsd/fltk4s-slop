package regress

import fltk.*

/** Regression: `Fl_Scroll` keeps its two scrollbars as its last children.
  * Removing "all children" by index removed them too (go-fltk #105), after
  * which the scroll crashes or never scrolls again. `clear()` (FLTK's
  * `Fl_Scroll::clear`) and `contents` must leave the scrollbars alone.
  */
object ScrollClear extends harness.Example:
  def source = harness.Source.regression(
    "Fl_Scroll clear keeps its scrollbars",
    harness.Ref("go-fltk #105: removing all children removed the scrollbars", "https://github.com/pwiecz/go-fltk/issues/105"),
    harness.Ref("MoonFLTK scrollclear skips the scrollbars", harness.Project.MoonFltk.url("src/group.cc#L45-L63")),
    harness.Ref("FLTK Fl_Scroll::clear keeps them", harness.Project.Fltk.url("src/Fl_Scroll.cxx#L23-L34")),
  )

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
