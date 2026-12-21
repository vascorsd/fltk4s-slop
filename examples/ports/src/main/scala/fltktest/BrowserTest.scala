// Ported from FLTK `test/browser.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/browser.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/browser.cxx: a browser showing a text file (by default the
  * program's own source, whose opening comment shows the `@` format codes),
  * with buttons that scroll a line to the top, bottom or middle, swap two
  * selected lines and sort them, choices for the browser's type and `when`,
  * and a terminal where the browser's callback reports.
  *
  * The original takes the file name from the command line; this port always
  * shows its copy of `browser.cxx` (in `assets/`).
  */
object BrowserTest:
  private val whenItems: Seq[(String, CallbackTrigger)] = Seq(
    "FL_WHEN_NEVER"             -> CallbackTrigger.Never,
    "FL_WHEN_CHANGED"           -> CallbackTrigger.Changed,
    "FL_WHEN_NOT_CHANGED"       -> CallbackTrigger.NotChanged,
    "FL_WHEN_RELEASE"           -> CallbackTrigger.Release,
    "FL_WHEN_RELEASE_ALWAYS"    -> CallbackTrigger.ReleaseAlways,
    "FL_WHEN_ENTER_KEY"         -> CallbackTrigger.EnterKey,
    "FL_WHEN_ENTER_KEY_ALWAYS"  -> CallbackTrigger.EnterKeyAlways,
    "FL_WHEN_ENTER_KEY_CHANGED" -> CallbackTrigger.EnterKeyChanged,
    // the menu path is the label: '+' is fine, '/' would make a submenu
    "FL_WHEN_ENTER_KEY + FL_WHEN_RELEASE_ALWAYS" -> (CallbackTrigger.EnterKeyChanged | CallbackTrigger.ReleaseAlways)
  )

  def main(args: Array[String]): Unit =
    val fname  = "browser.cxx"
    val window = DoubleWindow(720, 520, fname)
    val browser = SelectBrowser(0, 0, window.w, 350, "")
    browser.typeCode = BrowserType.Multi.code
    try browser.load(s"assets/$fname")
    catch
      case e: java.io.FileNotFoundException =>
        Dialog.message(s"Can't load '$fname'\n${e.getMessage}\n")
        browser.add("This is a test of how the browser draws lines.")
        browser.add("This is a second line.")
        browser.add("This is a third.")
        browser.add("@bBold text")
        browser.add("@iItalic text")
    browser.position = 0 // vposition(0)

    val field = IntInput(55, 350, window.w - 55, 25, "Line #:")

    val top     = Button(0, 375, 80, 25, "Top")
    val bottom  = Button(80, 375, 80, 25, "Bottom")
    val middle  = Button(160, 375, 80, 25, "Middle")
    val visible = Button(240, 375, 80, 25, "Make Vis.")
    def showCb(o: Widget): Unit =
      val line = field.value.toIntOption.getOrElse(0) // atoi
      if line == 0 then
        Dialog.alert("Please enter a number in the text field\nbefore clicking on the buttons.")
      else if o.raw == top.raw then browser.topLine = line
      else if o.raw == bottom.raw then browser.bottomLine(line)
      else if o.raw == middle.raw then browser.middleLine(line)
      else browser.makeVisible(line)
    for b <- Seq[Widget](field, top, bottom, middle, visible) do b.setCallback(showCb)

    val swap = Button(320, 375, 80, 25, "Swap")
    swap.setCallback { _ =>
      // find two selected items (FLTK's lines are numbered from 1: the
      // original's loop from 0 also asks about line 0, which is never selected)
      val sel = (1 to browser.size).filter(browser.selected).take(2)
      if sel.size == 2 then browser.swap(sel(0), sel(1))
    }
    swap.tooltip = "Swaps two selected lines\n(Use CTRL-click to select two lines)"

    val sort = Button(400, 375, 80, 25, "Sort")
    sort.setCallback(_ => browser.sort()) // FL_SORT_ASCENDING is sort()'s default

    val btype = Choice(480, 375, 80, 25, "")
    for t <- Seq("Normal", "Select", "Hold", "Multi") do { val _ = btype.addItem(t) }
    btype.setCallback { _ =>
      for t <- 1 to browser.size do browser.deselect(t)
      browser.deselect(1) // leave focus box on first line
      btype.text(btype.value) match
        case Some("Normal") => browser.typeCode = BrowserType.Normal.code
        case Some("Select") => browser.typeCode = BrowserType.Select.code
        case Some("Hold")   => browser.typeCode = BrowserType.Hold.code
        case Some("Multi")  => browser.typeCode = BrowserType.Multi.code
        case _              => ()
      browser.redraw()
    }
    btype.value = 3
    btype.tooltip = "Changes the browser type()"

    val wtype = Choice(560, 375, 160, 25, "")
    wtype.textSize = 8
    for (name, _) <- whenItems do { val _ = wtype.addItem(name) }
    wtype.setCallback { _ =>
      if wtype.value >= 0 then browser.when = whenItems(wtype.value)._2
    }
    wtype.value = 4 // FL_WHEN_RELEASE_ALWAYS is Fl_Browser's default

    // Small terminal window for callback messages
    val tty = Terminal(0, 400, 720, 120)
    tty.historyRows = 50 // history_lines()
    tty.ansi = true

    browser.setCallback { _ =>
      tty.append(s"callback, selection = \u001b[31m${browser.value}\u001b[0m, event_clicks = \u001b[32m${App.eventClicks}\u001b[0m\n")
    }

    window.resizable(browser)
    window.end()
    window.show()
    App.run()
