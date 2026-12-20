// Ported from FLTK `test/adjuster.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/adjuster.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/adjuster.cxx: two `Fl_Adjuster`s (one wide, one tall), each
  * showing its formatted value in a box next to it.
  */
object Adjuster:
  def adjcb(a: fltk.Adjuster, b: Frame): Unit =
    b.label = a.format // FLTK formats into the box's label buffer
    b.redraw()

  def main(args: Array[String]): Unit =
    val window = DoubleWindow(320, 100, "adjuster") // argv[0]
    val b1 = Frame(20, 30, 80, 25)
    b1.box = BoxType.DownBox
    b1.color = Color.White
    val a1 = fltk.Adjuster(20 + 80, 30, 3 * 25, 25)
    a1.setCallback(adjcb(_, b1))
    adjcb(a1, b1)

    val b2 = Frame(20 + 80 + 4 * 25, 30, 80, 25)
    b2.box = BoxType.DownBox
    b2.color = Color.White
    val a2 = fltk.Adjuster(b2.x + b2.w, 10, 25, 3 * 25)
    a2.setCallback(adjcb(_, b2))
    adjcb(a2, b2)

    window.resizable(window)
    window.end()
    window.show()
    App.run()
