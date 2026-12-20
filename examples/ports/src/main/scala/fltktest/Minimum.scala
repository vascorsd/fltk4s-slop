// Ported from FLTK `test/minimum.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/minimum.cxx
//   Copyright 1998-2017 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/minimum.cxx: a check of FLTK's minimal update. The slider's
  * label purposely sticks out of it (and isn't erased when it moves); only
  * the slider itself should be redrawn when it changes.
  */
object Minimum:
  def main(args: Array[String]): Unit =
    val window = DoubleWindow(400, 320, "minimum") // argv[0]
    val box = Frame(10, 10, 300, 300,
      "MINIMUM UPDATE TEST\n" +
      "\n" +
      "The slider on the right purposely\n" +
      "draws outside its boundaries.\n" +
      "Moving it should leave old copies\n" +
      "of the label.  These copies should\n" +
      "*not* be erased by any actions\n" +
      "other than hiding and showing\n" +
      "of that portion of the window\n" +
      "or changing the button that\n" +
      "intersects them.")
    box.box = BoxType.EngravedFrame
    window.resizable(box)
    val s = Slider(320, 10, 20, 300, "Too_Big_Label")
    s.align = Align(0)
    fltk.Button(20, 270, 100, 30, "Button")
    ReturnButton(200, 270, 100, 30, "Button")
    window.end() // (FLTK's show() leaves the window as the current group; ending it changes nothing visible)
    window.show()
    App.run()
