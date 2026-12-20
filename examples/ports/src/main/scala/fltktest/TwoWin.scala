// Ported from FLTK `test/twowin.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/twowin.cxx
//   Copyright 1998-2015 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/twowin.cxx: two windows, each with a button and an input. The
  * button in one window moves the keyboard focus to the input in the other.
  */
object TwoWin:
  def main(args: Array[String]): Unit =
    val win1 = DoubleWindow(200, 200, "")
    val bb1  = Button(10, 10, 100, 100, "b1")
    val b1   = Input(10, 150, 100, 25)
    win1.label = "win1"
    win1.end()

    val win2 = DoubleWindow(200, 200, "")
    val bb2  = Button(10, 10, 100, 100, "b2")
    val b2   = Input(10, 150, 100, 25)
    win2.label = "win2"
    win2.end()

    bb1.setCallback(_ => b2.takeFocus())
    bb2.setCallback(_ => b1.takeFocus())

    win1.setPos(200, 200)
    win2.setPos(400, 200)

    win1.show()
    win2.show()
    App.run()
