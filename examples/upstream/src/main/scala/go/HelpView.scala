// Ported from go-fltk `examples/helpview/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/helpview/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/upstream/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package go

import fltk.*

/** go-fltk examples/helpview/main.go: an HTML list in a HelpView, with
  * buttons scrolling to the top and the bottom.
  */
object HelpView extends harness.Example:
  def source = harness.Source.goFltk("examples/helpview/main.go")

  private var helpView: fltk.HelpView = null
  private var scrollToTop, scrollToBottom: Button = null

  def run(): Unit =
    val win = Window(300, 135, "")
    helpView = fltk.HelpView(5, 5, 290, 100)
    val helpContent = (0 until 100).map(i => s"<li>$i</li>").mkString("List:<ul>", "", "</ul>The end")
    helpView.value = helpContent
    scrollToTop = Button(5, 110, 65, 20, "Top")
    scrollToBottom = Button(155, 110, 65, 20, "Bottom")
    scrollToBottom.setCallback { _ =>
      println("Scrolling to bottom")
      helpView.topLine = 1000000
      helpView.topLine = helpView.topLine - helpView.h
    }
    scrollToTop.setCallback { _ =>
      println("Scrolling to top")
      helpView.topLine = 0
    }
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    assert(helpView.value.exists(_.endsWith("</ul>The end")))
    assert(helpView.topLine == 0)
    scrollToBottom.doCallback()
    val bottom = helpView.topLine
    assert(bottom > 0, s"scrolled to $bottom")
    scrollToTop.doCallback()
    assert(helpView.topLine == 0)
    assert(helpView.find("The end").isDefined)
