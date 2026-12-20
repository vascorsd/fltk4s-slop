// Ported from FLTK `test/minimum.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/minimum.cxx
//   Copyright 1998-2017 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/minimum.cxx: a check of FLTK's minimal update. The slider's
  * label purposely sticks out of it (and isn't erased when it moves); only
  * the slider itself should be redrawn when it changes.
  */
object Minimum extends harness.Example:
  def source = harness.Source.fltk("test/minimum.cxx")

  private var window: DoubleWindow = null
  private var box: Frame           = null
  private var s: Slider            = null

  def run(): Unit =
    window = DoubleWindow(400, 320, "minimum") // argv[0]
    box = Frame(10, 10, 300, 300,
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
    s = Slider(320, 10, 20, 300, "Too_Big_Label")
    s.align = Align(0)
    fltk.Button(20, 270, 100, 30, "Button")
    ReturnButton(200, 270, 100, 30, "Button")
    window.end() // (FLTK's show() leaves the window as the current group; ending it changes nothing visible)
    window.show()
    App.run()

  override def selfTest(): Unit =
    assert(s.align == Align(0) && s.label == "Too_Big_Label")
    // the label (centered, not inside) is wider than the 20 px slider
    val (lw, _) = s.measureLabel
    assert(lw > s.w, s"label is $lw px wide, slider ${s.w}")
    // moving the slider asks for a partial redraw of the slider only
    // (Fl_Valuator::value_damage: FL_DAMAGE_EXPOSE); the window is only told
    // that a child changed
    window.clearDamage()
    s.clearDamage()
    s.value = 0.7
    assert(s.damage.has(Damage.Expose) && !s.damage.has(Damage.All) && window.damage == Damage.Child,
      s"slider damage ${s.damage.code}, window damage ${window.damage.code}")
    // the box is the resizable: it grows with the window
    window.resize(window.x, window.y, 500, 420)
    assert(box.w == 400 && box.h == 400 && s.x == 420, s"box ${box.w}x${box.h}, slider at ${s.x}")
