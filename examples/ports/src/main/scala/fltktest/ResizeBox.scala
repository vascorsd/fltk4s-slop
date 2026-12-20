// Ported from FLTK `test/resizebox.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resizebox.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/resizebox.cxx: a ring of boxes around a hole, and radio
  * buttons that make a zero-width or zero-height box along one side of the
  * hole the window's resizable (or none: "off"). Resizing the window shows
  * how the boxes on either side of that line move or stretch.
  */
object ResizeBox:
  var big = false
  def w1: Int = if big then 60 else 40
  val B       = 0
  def w3: Int = 5 * w1 + 6 * B

  private var window: DoubleWindow = null
  private var box: Frame           = null

  def bCb(w: Int): Unit =
    if window.w != w3 || window.h != w3 then
      Dialog.message("Put window back to minimum size before changing")
    else
      window.initSizes()
      if w == 0 then
        box.hide(); window.box = BoxType.FlatBox; window.makeResizable(false)
      else
        w match
          case 8 => box.resize(w1 + B, w1, 2 * w1, B)
          case 2 => box.resize(w1 + B, w1 + B + 2 * w1, 2 * w1, B)
          case 4 => box.resize(w1 + B, w1, B, 2 * w1)
          case 6 => box.resize(w1 + B + 2 * w1, w1 + B, B, 2 * w1)
          case _ => ()
        window.box = BoxType.NoBox
        if w == 6 || w == 4 then box.label = "re\nsiz\nab\nle"
        else box.label = "resizable"
        box.show()
        window.resizable(box)
        window.redraw()

  def main(args: Array[String]): Unit =
    window = DoubleWindow(w3, w3, "")
    window.box = BoxType.NoBox
    for x <- 0 until 4; y <- 0 until 4 do
      if !((x == 1 || x == 2) && (y == 1 || y == 2)) then
        val n = Frame(x * (B + w1) + B, y * (B + w1) + B, w1, w1)
        n.box = BoxType.EngravedBox // FL_FRAME_BOX
        n.color = Color.byIndex(x + y + 8)
    def frame(x: Int, y: Int, w: Int, h: Int, c: Int): Unit =
      val n = Frame(x, y, w, h)
      n.box = BoxType.EngravedBox
      n.color = Color.byIndex(c)
    frame(B, 4 * w1 + 5 * B, 4 * w1 + 3 * B, w1, 12)
    frame(4 * w1 + 5 * B, B, w1, 5 * w1 + 4 * B, 13)
    frame(w1 + B + B, w1 + B + B, 2 * w1 + B, 2 * w1 + B, 8)

    def radio(x: Int, y: Int, label: String, v: Int): RadioButton =
      val r = RadioButton(x, y, 20, 20, label)
      r.setCallback(_ => bCb(v))
      r
    val b = radio(w1 + B + 50, w1 + B + 30, "@6>", 6)
    radio(w1 + B + 30, w1 + B + 10, "@8>", 8)
    radio(w1 + B + 10, w1 + B + 30, "@4>", 4)
    radio(w1 + B + 30, w1 + B + 50, "@2>", 2)
    radio(w1 + B + 30, w1 + B + 30, "off", 0)

    box = Frame(0, 0, 0, 0, "resizable")
    box.box = BoxType.FlatBox
    box.color = Color.Dark2
    b.value = true
    b.doCallback()
    window.end()

    window.sizeRange(w3, w3)
    window.show()
    App.run()
