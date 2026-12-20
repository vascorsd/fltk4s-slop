package learn.recipes

import fltk.*
import harness.Find

/** A list of options longer than the window, in a Scroll, with a button that
  * scrolls back to the top. Fl_Scroll works out its scroll position from its
  * children each time it draws (`si.vscroll.pos = innerchild.y - child.t` in
  * `Fl_Scroll::recalc_scrollbars`, src/Fl_Scroll.cxx), so the content is one
  * group starting at the Scroll's corner: children placed with a margin
  * directly in the Scroll would lose it on `scrollTo(0, 0)`.
  */
object ScrollingArea extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/ScrollingArea.scala",
    "I want an area that scrolls when its content is bigger than the window",
    harness.Ref("iced: scrollable example", "https://github.com/iced-rs/iced/tree/master/examples/scrollable"),
    harness.Ref("Fl_Scroll (FLTK 1.4)", "https://www.fltk.org/doc-1.4/classFl__Scroll.html"),
  )
  def run(): Unit = _root_.recipes.ScrollingArea.main(Array.empty)

  override def selfTest(): Unit =
    val scroll  = Find.all[Scroll].head
    val options = Find.all[CheckButton]
    val top     = Find.labelled[Button]("Back to top")
    assert(options.size == 30 && options.last.label == "Option 30", s"${options.size} options")
    assert(scroll.contents.size == 1 && scroll.contents.head.isGroup, s"scroll children ${scroll.contents}")

    // Fl_Scroll shows or hides its scrollbars when it draws (Fl_Scroll::draw).
    App.flush()
    assert(scroll.scrollbar.visible && !scroll.hscrollbar.visible, "want only the vertical scrollbar")
    assert(scroll.yposition == 0 && options.head.y == scroll.y + 10, s"at ${scroll.yposition}, first option at y ${options.head.y}")
    // The last option is below the visible area.
    assert(options.last.y > scroll.y + scroll.h, s"last option at y ${options.last.y}")

    scroll.scrollTo(0, 400) // what dragging the scrollbar does (Fl_Scroll::scrollbar_cb)
    assert(scroll.yposition == 400, s"at ${scroll.yposition}")
    assert(options(13).y == scroll.y && options.head.y == scroll.y + 10 - 400, s"option 14 at y ${options(13).y}")

    top.doCallback()
    App.flush() // a draw must not move it again
    assert(scroll.yposition == 0 && options.head.y == scroll.y + 10, s"back at ${scroll.yposition}, first at y ${options.head.y}")
    assert(scroll.xposition == 0 && options.head.x == 20, s"x position ${scroll.xposition}, first at x ${options.head.x}")

    scroll.scrollTo(0, 300) // the screenshot: options 11 to 18 in view
    App.flush()
    assert(scroll.yposition == 300 && options(10).y == scroll.y + 10, s"at ${scroll.yposition}")
