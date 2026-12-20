// Ported from FLTK `test/windowfocus.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/windowfocus.cxx
//   Copyright 1998-2015 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/windowfocus.cxx: typing in the input pops up a second window
  * beside the first; the keyboard focus must stay on the input so typing
  * can go on.
  */
object WindowFocus extends harness.Example:
  def source = harness.Source.fltk("test/windowfocus.cxx")

  var win1, win2: DoubleWindow = null
  var input1: Input            = null

  private def popup(): Unit =
    win2.setPos(win1.x + win1.w, win1.y)
    win2.show()
    win2.waitForExpose()
    val _ = input1.takeFocus()

  def run(): Unit =
    win1 = DoubleWindow(300, 200, "")
    win1.label = "show() focus test"

    val b = Frame(10, 10, 280, 130)
    b.label = "Type something to pop the subwindow up. " +
      "The focus should stay on the input, " +
      "and you should be able to continue typing."
    b.align = Align.Wrap | Align.Left | Align.Inside

    input1 = Input(10, 150, 150, 25)
    input1.when = CallbackTrigger.Changed
    input1.setCallback(_ => popup())

    win1.end()

    win2 = DoubleWindow(300, 200, "")
    win2.label = "window2"
    win2.end()

    win1.show()
    App.run()

  private def focusOnInput = App.focus.exists(_.widgetPtr == input1.widgetPtr)

  override def selfTest(): Unit =
    assert(!win2.shown, "window2 is up before any typing")
    // type a character: the input's callback (FL_WHEN_CHANGED) pops window2 up
    input1.value = "a"
    input1.doCallback()
    assert(win2.shown && win2.visible, "typing didn't pop window2 up")
    assert(win2.x == win1.x + win1.w && win2.y == win1.y, s"window2 at ${win2.x},${win2.y}, window1 ${win1.x},${win1.y} ${win1.w}")
    // the focus is on the input right after popup(): this shows only that its
    // take_focus() still works once window2 is shown. Whether the focus stays
    // there once the window system activates window2 depends on this app
    // being the active one, so that isn't checked.
    assert(focusOnInput, s"focus on ${App.focus} after the popup")
