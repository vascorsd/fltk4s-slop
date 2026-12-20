package fltktest

import fltk.*
import harness.Find

/** Checks [[Minimum]] from outside: the slider's label sticks out of it,
  * moving the slider damages only the slider, and the box is the resizable.
  */
object MinimumCheck extends harness.Example:
  def source = harness.Source.fltk("test/minimum.cxx")
  def run(): Unit = _root_.fltktest.Minimum.main(Array.empty)

  override def selfTest(): Unit =
    val window = Find.window
    val box    = Find.all[Frame].head
    val s      = Find.labelled[Slider]("Too_Big_Label")
    assert(s.align == Align(0))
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
