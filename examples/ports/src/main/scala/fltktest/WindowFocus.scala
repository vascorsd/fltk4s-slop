// Ported from FLTK `test/windowfocus.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/windowfocus.cxx
//   Copyright 1998-2015 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/windowfocus.cxx: typing in the input pops up a second window
  * beside the first; the keyboard focus must stay on the input so typing
  * can go on.
  */
object WindowFocus:
  def main(args: Array[String]): Unit =
    val win1 = DoubleWindow(300, 200, "")
    win1.label = "show() focus test"

    val b = Frame(10, 10, 280, 130)
    b.label = "Type something to pop the subwindow up. " +
      "The focus should stay on the input, " +
      "and you should be able to continue typing."
    b.align = Align.Wrap | Align.Left | Align.Inside

    val input1 = Input(10, 150, 150, 25)
    input1.when = CallbackTrigger.Changed

    win1.end()

    val win2 = DoubleWindow(300, 200, "")
    win2.label = "window2"
    win2.end()

    input1.setCallback { _ =>
      win2.setPos(win1.x + win1.w, win1.y)
      win2.show()
      win2.waitForExpose()
      val _ = input1.takeFocus()
    }

    win1.show()
    App.run()
