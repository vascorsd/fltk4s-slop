// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** A list of options longer than the window, in a Scroll: the scrollbar
  * appears because the content reaches past the bottom of the Scroll. A button
  * below it scrolls back to the top.
  */
object ScrollingArea:
  def main(args: Array[String]): Unit =
    val window = Window(320, 300, "Scrolling")
    val scroll = Scroll(0, 0, 320, 250)
    scroll.scrollType = ScrollType.Vertical // a vertical scrollbar, only when needed

    // One group for all the content, starting at the Scroll's top-left corner:
    // the Scroll measures its children, and this keeps the margins in the group.
    val content = Group(0, 0, 300, 30 * 30 + 10)
    for i <- 1 to 30 do
      CheckButton(20, 10 + (i - 1) * 30, 260, 25, s"Option $i")
    content.end()
    scroll.end()

    val top = Button(110, 260, 100, 30, "Back to top")
    window.end()
    window.resizable(scroll)

    top.setCallback(_ => scroll.scrollTo(0, 0)) // (0, 0): the content's top-left corner

    window.show()
    App.run()
