// Ported from zfltk `examples/valuators.zig`
//   https://github.com/MoAlyousef/zfltk/blob/e73965b6ea4bfc41b8f216d3653358569eef4a52/examples/valuators.zig
//   Copyright (c) 2021 Mohammed Alyousef. MIT: examples/upstream/licenses/zfltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package zfltk

import fltk.*

/** zfltk examples/valuators.zig (MIT, Mohammed Alyousef): four valuators
  * stacked in a Pack with 40px spacing.
  */
object Valuators extends harness.Example:
  def source = harness.Source.zfltk("examples/valuators.zig")

  private var pack: Pack           = null
  private var slider: HorNiceSlider = null
  private var counter: Counter     = null

  def run(): Unit =
    App.setScheme(Scheme.Gtk)
    val win = Window(400, 300, "Valuators")
    pack = Pack(0, 0, 400, 300)
    pack.spacing = 40
    slider = HorNiceSlider(0, 0, 0, 40, "Slider")
    val sb = Scrollbar(0, 0, 0, 40, "Scrollbar").withType(ScrollbarType.HorizontalNice.code)
    counter = Counter(0, 0, win.w, 40, "Counter")
    Adjuster(0, 0, 0, 40, "Adjuster")
    pack.end()
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    // A vertical Pack stretches children to its width and stacks them with the spacing.
    val ys = pack.children.map(_.y)
    assert(pack.children.forall(_.w == 400), pack.children.map(_.w).toString)
    assert(ys == Seq(0, 80, 160, 240), ys.toString)
    slider.value = 0.25
    slider.sliderSize = 0.3f
    assert(slider.value == 0.25 && math.abs(slider.sliderSize - 0.3) < 1e-6)
    counter.value = 3.0
    assert(counter.value == 3.0)
