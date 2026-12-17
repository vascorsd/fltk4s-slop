// Ported from FLTK `test/twowin.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/twowin.cxx
//   Copyright 1998-2015 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/twowin.cxx: two windows, each with a button and an input. The
  * button in one window moves the keyboard focus to the input in the other.
  */
object TwoWin extends harness.Example:
  def source = harness.Source.fltk("test/twowin.cxx")

  var b1, b2: Input    = null
  var bb1, bb2: Button = null
  var win1, win2: DoubleWindow = null

  def run(): Unit =
    win1 = DoubleWindow(200, 200, "")
    bb1 = Button(10, 10, 100, 100, "b1")
    bb1.setCallback(_ => b2.takeFocus())
    b1 = Input(10, 150, 100, 25)
    win1.label = "win1"
    win1.end()

    win2 = DoubleWindow(200, 200, "")
    bb2 = Button(10, 10, 100, 100, "b2")
    bb2.setCallback(_ => b1.takeFocus())
    b2 = Input(10, 150, 100, 25)
    win2.label = "win2"
    win2.end()

    win1.setPos(200, 200)
    win2.setPos(400, 200)

    win1.show()
    win2.show()
    App.run()

  private def same(a: Option[Widget], b: Widget) = a.exists(_.widgetPtr == b.widgetPtr)

  override def selfTest(): Unit =
    assert(win1.x == 200 && win2.x == 400, s"positions ${win1.x}, ${win2.x}")
    bb1.doCallback()
    assert(same(App.focus, b2), s"b1 didn't move the focus to win2's input: ${App.focus}")
    bb2.doCallback()
    assert(same(App.focus, b1), s"b2 didn't move the focus to win1's input: ${App.focus}")
