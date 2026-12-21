// Ported from FLTK `test/resize.fl` (a FLUID file, translated by hand)
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resize.fl
//   The file has no copyright line; FLTK is Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/resize.fl: buttons that move the window by 50 pixels and grow
  * or shrink it by 20, to test program-generated resizes.
  */
object Resize:
  def main(args: Array[String]): Unit =
    val window = DoubleWindow(366, 261, "")
    def move(dx: Int, dy: Int): Widget => Unit = o =>
      o.window.foreach(w => w.setPos(w.x + dx, w.y + dy))
    def grow(d: Int): Widget => Unit = o =>
      o.window.foreach(w => w.setSize(w.w + d, w.h + d))

    Button(20, 40, 40, 40, "@<-").setCallback(move(-50, 0))
    Button(60, 80, 40, 40, "@2->").setCallback(move(0, 50))
    Button(100, 40, 40, 40, "@->").setCallback(move(50, 0))
    Button(60, 0, 40, 40, "@8->").setCallback(move(0, -50))
    val growButton = Button(30, 130, 110, 40, "grow")
    growButton.labelFont = Font.HelveticaBold
    growButton.labelSize = 18
    growButton.setCallback(grow(20))
    val shrinkButton = Button(30, 190, 110, 40, "shrink")
    shrinkButton.labelFont = Font.HelveticaBold
    shrinkButton.labelSize = 18
    shrinkButton.setCallback(grow(-20))
    val text = Frame(150, 10, 160, 220,
      "This is a test of program-generated resize() of a window.  The window should move or resize once when each button is clicked.  The program and window manager should not go into fits echoing resizes back and forth!")
    text.box = BoxType.BorderBox
    text.align = Align.Wrap | Align.Inside | Align.Left // align 148
    window.resizable(window)
    window.end()
    window.show()
    App.run()
