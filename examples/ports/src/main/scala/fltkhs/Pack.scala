// Ported from fltkhs-demos `src/Examples/pack.hs`
//   https://github.com/deech/fltkhs-demos/blob/64ed6dfd281d309535ea94d6396c0260395b37d0/src/Examples/pack.hs
//   Copyright (c) 2015 Aditya Siram. MIT: examples/ports/licenses/fltkhs-demos-MIT.txt
// which was itself ported from FLTK `test/pack.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/pack.cxx
//   Copyright 1998-2022 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkhs

import fltk.*

/** fltkhs-demos src/Examples/pack.hs (MIT, Aditya Siram), itself FLTK's
  * test/pack.cxx: 24 buttons in a Pack inside a Scroll; radio light buttons
  * switch the pack direction, a slider sets the spacing.
  */
object Pack:
  def main(args: Array[String]): Unit =
    val w        = DoubleWindow(360, 370, "")
    val scrolled = Scroll(10, 10, 340, 285)
    val pack     = fltk.Pack(10, 10, 340, 285)
    pack.box = BoxType.DownFrame
    for i <- 1 to 24 do Button(25 + i * 10, 25 + i * 10, 25, 25, s"b$i")
    pack.end()
    // pack.hs's `setResizable w (Just w)`; FLTK's pack.cxx makes the pack the resizable
    w.resizable(w)
    scrolled.end()

    def typeCb(t: PackType): Unit =
      pack.children.foreach(_.resize(0, 0, 25, 25))
      pack.resize(scrolled.x, scrolled.y, scrolled.w, scrolled.h)
      pack.parent.foreach { p =>
        p.redraw()
        pack.packType = t
        pack.redraw()
      }

    val lb1 = LightButton(10, 305, 165, 25, "HORIZONTAL").withType(ButtonType.Radio.code)
    lb1.setCallback(_ => typeCb(PackType.Horizontal))
    val lb2 = LightButton(185, 305, 165, 25, "VERTICAL").withType(ButtonType.Radio.code)
    lb2.value = true
    lb2.setCallback(_ => typeCb(PackType.Vertical))
    val vs = HorValueSlider(100, 335, 250, 25, "Spacing: ")
    vs.align = Align.Left
    vs.setRange(0, 30)
    vs.setStep(1)
    vs.setCallback { s => pack.spacing = s.value.toInt; scrolled.redraw() }
    w.end()
    w.show()
    App.run()
