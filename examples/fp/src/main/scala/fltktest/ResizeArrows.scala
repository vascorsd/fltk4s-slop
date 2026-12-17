// Ported from FLTK `test/resize-arrows.cxx` (and `test/resize-arrows.h`)
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resize-arrows.cxx
//   Copyright 1998-2020 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// Copied from examples/upstream/src/main/scala/fltktest/ResizeArrows.scala (the fp project doesn't depend on it).

package fltktest

import fltk.*

/** The arrow boxes of FLTK's resize examples (test/resize-arrows.cxx): a
  * Harrow is an Fl_Box with a horizontal arrow across the middle, a Varrow
  * one with a vertical arrow down the middle, black on white, no border.
  */
private[fltktest] object ResizeArrows:
  /** Harrow: the label goes below the box. */
  def harrow(x: Int, y: Int, w: Int, h: Int, label: String): Frame =
    val b = Frame(x, y, w, h, label)
    b.align = Align.Bottom
    b.box = BoxType.NoBox
    b.color = Color.White
    b.draw({ b =>
      val old    = Draw.drawColor
      val (dx, dy) = (5, 4)
      val my     = b.y + b.h / 2
      Draw.rectfWithColor(b.x, b.y, b.w, b.h, Color.White)
      Draw.setDrawColor(Color.Black)
      Draw.polygon(b.x, my, b.x + dx, my - dy, b.x + dx, my + dy)
      Draw.line(b.x + dx, my, b.x + b.w - dx, my)
      Draw.polygon(b.x + b.w, my, b.x + b.w - dx, my + dy, b.x + b.w - dx, my - dy)
      Draw.setDrawColor(old)
    }, superDraw = false)
    b

  /** Varrow: the label goes right of the box. */
  def varrow(x: Int, y: Int, w: Int, h: Int, label: String): Frame =
    val b = Frame(x, y, w, h, label)
    b.align = Align.Right
    b.box = BoxType.NoBox
    b.color = Color.White
    b.draw({ b =>
      val old    = Draw.drawColor
      val (dx, dy) = (4, 5)
      val mx     = b.x + b.w / 2
      Draw.rectfWithColor(b.x, b.y, b.w, b.h, Color.White)
      Draw.setDrawColor(Color.Black)
      Draw.polygon(mx - dx, b.y + dy, mx, b.y, mx + dx, b.y + dy)
      Draw.line(mx, b.y + dy, mx, b.y + b.h - dy)
      Draw.polygon(mx - dx, b.y + b.h - dy, mx + dx, b.y + b.h - dy, mx, b.y + b.h)
      Draw.setDrawColor(old)
    }, superDraw = false)
    b
