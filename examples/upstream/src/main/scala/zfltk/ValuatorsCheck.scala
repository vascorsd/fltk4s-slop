package zfltk

import fltk.*
import harness.Find

/** Checks [[Valuators]] from outside: the Pack stretches its four
  * valuators to its width and stacks them 40 px apart; the slider and the
  * counter keep the values set.
  */
object ValuatorsCheck extends harness.Example:
  def source = harness.Source.zfltk("examples/valuators.zig")
  def run(): Unit = _root_.zfltk.Valuators.main(Array.empty)

  override def selfTest(): Unit =
    val pack    = Find.all[Pack].head
    val slider  = Find.all[HorNiceSlider].head
    val counter = Find.all[Counter].head
    // A vertical Pack stretches children to its width and stacks them with the spacing.
    val ys = pack.children.map(_.y)
    assert(pack.children.forall(_.w == 400), pack.children.map(_.w).toString)
    assert(ys == Seq(0, 80, 160, 240), ys.toString)
    slider.value = 0.25
    slider.sliderSize = 0.3f
    assert(slider.value == 0.25 && math.abs(slider.sliderSize - 0.3) < 1e-6)
    counter.value = 3.0
    assert(counter.value == 3.0)
