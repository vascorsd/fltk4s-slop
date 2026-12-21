package fltktest

import scala.collection.mutable.ListBuffer

import fltk.*
import harness.Find

/** Checks [[BrowserTest]] from outside: the browser shows the file line for
  * line, as a multi browser; Top, Bottom, Middle and Make Vis. scroll the
  * line in the field to the top, bottom or middle (an empty field gets an
  * alert instead); Swap swaps the two selected lines; Sort sorts the lines
  * by `strcmp` (src/Fl_Browser_.cxx:1014-1021); the choices set the type
  * (deselecting all) and `when`; the callback reports in the terminal, its
  * ANSI colors interpreted.
  */
object BrowserTestCheck extends harness.Example:
  def source = harness.Source.fltk("test/browser.cxx")
  def run(): Unit = _root_.fltktest.BrowserTest.main(Array.empty)

  override def selfTest(): Unit =
    val window  = Find.window
    val browser = Find.all[SelectBrowser].head
    val field   = Find.labelled[IntInput]("Line #:")
    val Seq(btype, wtype) = Find.all[Choice].sortBy(_.x): @unchecked
    val tty     = Find.all[Terminal].head
    val file    = java.nio.file.Files.readAllLines(java.nio.file.Paths.get(harness.Assets("browser.cxx"))).toArray.map(_.toString).toList :+ ""
      // load adds a last, empty line after the file's final newline (src/Fl_Browser_load.cxx:43-52)
    // topline() is the line of top_, which only drawing updates (Fl_Browser_::update_top, called
    // from draw, src/Fl_Browser_.cxx): flush the drawing first
    def top(): Int = { App.flush(); browser.topLine }
    def lines   = (1 to browser.size).map(i => browser.text(i).getOrElse("")).toList

    assert(window.label == "browser.cxx", window.label)
    assert(browser.size == file.size && lines == file, s"${browser.size} lines, file has ${file.size}")
    assert(browser.typeCode == BrowserType.Multi.code && btype.value == 3 && btype.text(3).contains("Multi"), "type")
    assert(wtype.value == 4 && wtype.textSize == 8 && browser.when == CallbackTrigger.ReleaseAlways, "when")
    assert(top() == 1, s"top line ${top()}")
    // FINDINGS 7.6: setting the top line scrolls, but reading it says the old one until drawn
    browser.topLine = 50
    assert(browser.topLine == 1 && top() == 50, s"top line read back before drawing: ${browser.topLine}")
    browser.topLine = 1
    assert(top() == 1)

    // no number: an alert, no scrolling
    val alerts = ListBuffer.empty[String]
    val closer = App.repeat(0.02) { _ =>
      App.modal.filter(_.shown).foreach { w => alerts += w.child(0).map(_.label).getOrElse(""); w.hide() }
    }
    try Find.press(Find.labelled[Button]("Top")) // the alert runs its own loop, where the closer hides it
    finally closer.cancel()
    assert(alerts.toList == List("Please enter a number in the text field\nbefore clicking on the buttons."), alerts.toString)
    assert(top() == 1)

    // scrolling: top puts it first; bottom last, so further up; middle in between
    Find.enter(field, "100")
    Find.press(Find.labelled[Button]("Top"))
    assert(top() == 100, s"Top: ${top()}")
    Find.press(Find.labelled[Button]("Bottom"))
    val atBottom = top()
    assert(atBottom < 100 && atBottom > 100 - 30, s"Bottom: $atBottom")
    Find.press(Find.labelled[Button]("Middle"))
    val atMiddle = top()
    assert(atMiddle > atBottom && atMiddle < 100 && math.abs((100 - atMiddle) - (100 - atBottom) / 2) <= 1,
      s"Middle: $atMiddle (bottom $atBottom)")
    // Make Vis.: a line far below is centered, as Middle does, give or take the rounding
    // (Fl_Browser_::display, src/Fl_Browser_.cxx:270-275); one already shown doesn't scroll;
    // the first line scrolls to the very top (:248)
    browser.topLine = 1
    assert(top() == 1)
    Find.press(Find.labelled[Button]("Make Vis."))
    val centered = top()
    assert(math.abs(centered - atMiddle) <= 1, s"Make Vis.: $centered (Middle: $atMiddle)")
    val pos = browser.position
    Find.enter(field, "101")
    Find.press(Find.labelled[Button]("Make Vis."))
    App.flush()
    assert(browser.position == pos, s"Make Vis. of a shown line scrolled: ${browser.position}, was $pos")
    Find.enter(field, "1")
    Find.press(Find.labelled[Button]("Make Vis."))
    assert(top() == 1 && browser.position == 0, s"Make Vis. 1: ${top()}, ${browser.position}")

    // swap the two selected lines
    val _ = browser.select(2); val _ = browser.select(4) // lines 1 and 3 are both "//"
    assert(file(1) != file(3))
    Find.press(Find.labelled[Button]("Swap"))
    assert(lines.take(5) == List(file(0), file(3), file(2), file(1), file(4)), lines.take(5).toString)

    // sort: strcmp order (the file is ASCII, so String order is byte order)
    Find.press(Find.labelled[Button]("Sort"))
    assert(lines == file.sorted, lines.take(5).toString)

    // the type choice: deselects everything
    assert(browser.selectedItems.nonEmpty)
    for (name, t) <- Seq("Hold" -> BrowserType.Hold, "Normal" -> BrowserType.Normal, "Select" -> BrowserType.Select) do
      Find.pickMenuItem(btype, name)
      btype.doCallback() // the items have no callbacks of their own
      assert(browser.typeCode == t.code && browser.selectedItems.isEmpty, s"$name: ${browser.typeCode}")

    // the when choice
    for (name, w) <- Seq("FL_WHEN_CHANGED" -> CallbackTrigger.Changed, "FL_WHEN_NEVER" -> CallbackTrigger.Never,
                         "FL_WHEN_ENTER_KEY + FL_WHEN_RELEASE_ALWAYS" -> CallbackTrigger(15)) do
      Find.pickMenuItem(wtype, name)
      wtype.doCallback()
      assert(browser.when == w, s"$name: ${browser.when}")

    // the callback reports in the terminal, without the escape sequences
    val _ = browser.select(5)
    browser.doCallback()
    val said = tty.text()
    assert("callback, selection = 5, event_clicks = \\d+".r.findFirstIn(said).isDefined && !said.contains("\u001b"), said)

    // back as it starts, for the screenshot (the terminal keeps the callback's line)
    browser.load(harness.Assets("browser.cxx"))
    browser.typeCode = BrowserType.Multi.code
    btype.value = 3
    wtype.value = 4
    wtype.doCallback()
    field.value = ""
    browser.position = 0
    assert(lines == file && browser.when == CallbackTrigger.ReleaseAlways && top() == 1, "not back as it starts")
