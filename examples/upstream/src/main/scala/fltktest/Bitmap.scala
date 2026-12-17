// Ported from FLTK `test/bitmap.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/bitmap.cxx
//   Copyright 1998-2021 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import scala.util.Using

import fltk.*

/** FLTK test/bitmap.cxx: a button with a bitmap (the sorceress XBM) and
  * toggle buttons that set the label alignment (left, right, top, bottom,
  * inside, text over image) and deactivate it.
  */
object Bitmap extends harness.Example:
  def source = harness.Source.fltk("test/bitmap.cxx")

  private var leftb, rightb, topb, bottomb, insideb, overb, inactb: ToggleButton = null
  private var b: Button        = null
  private var w: DoubleWindow  = null

  def buttonCb(): Unit =
    var i = Align.Center
    if leftb.value then i = i | Align.Left
    if rightb.value then i = i | Align.Right
    if topb.value then i = i | Align.Top
    if bottomb.value then i = i | Align.Bottom
    if insideb.value then i = i | Align.Inside
    if overb.value then i = i | Align.TextOverImage
    b.align = i
    if inactb.value then b.deactivate() else b.activate()
    w.redraw()

  def run(): Unit =
    w = DoubleWindow(400, 400, "bitmap")
    b = Button(140, 160, 120, 120, "Bitmap")
    // FLTK compiles pixmaps/sorceress.xbm in as an Fl_Bitmap; cfltk has no
    // Fl_Bitmap constructor, so the same file is loaded as Fl_XBM_Image (an Fl_Bitmap)
    Using.resource(XbmImage.load(harness.Assets("sorceress.xbm")))(img => b.image = Some(img))
    def toggle(x: Int, y: Int, ww: Int, l: String) =
      val t = ToggleButton(x, y, ww, 25, l)
      t.setCallback(_ => buttonCb())
      t
    leftb = toggle(25, 50, 50, "left")
    rightb = toggle(75, 50, 50, "right")
    topb = toggle(125, 50, 50, "top")
    bottomb = toggle(175, 50, 50, "bottom")
    insideb = toggle(225, 50, 50, "inside")
    overb = toggle(25, 75, 100, "text over")
    inactb = toggle(125, 75, 100, "inactive")
    w.resizable(w)
    w.end()
    w.show()
    App.run()

  private def click(t: ToggleButton): Unit = { t.value = !t.value; t.doCallback() }

  override def selfTest(): Unit =
    assert(b.image.exists(i => i.w == 75 && i.h == 75), s"bitmap is ${b.image.map(i => s"${i.w}x${i.h}")}")
    click(leftb); click(topb)
    assert(b.align == (Align.Left | Align.Top), s"align ${b.align.name}")
    click(insideb); click(overb)
    assert(b.align == (Align.Left | Align.Top | Align.Inside | Align.TextOverImage), s"align ${b.align.code}")
    click(leftb); click(topb); click(insideb); click(overb)
    assert(b.align == Align.Center)
    click(inactb)
    assert(!b.active, "inactive toggle didn't deactivate the button")
    click(inactb)
    assert(b.active)
