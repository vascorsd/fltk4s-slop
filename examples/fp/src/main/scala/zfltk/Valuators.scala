// Ported from zfltk `examples/valuators.zig`
//   https://github.com/MoAlyousef/zfltk/blob/e73965b6ea4bfc41b8f216d3653358569eef4a52/examples/valuators.zig
//   Copyright (c) 2021 Mohammed Alyousef. MIT: examples/upstream/licenses/zfltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/zfltk/Valuators.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package zfltk

import cats.effect.{IO, Resource}

import fltk.effect.*

/** zfltk examples/valuators.zig (MIT, Mohammed Alyousef): four valuators
  * stacked in a Pack with 40px spacing. A static layout: the program is the
  * resource that builds it.
  */
object Valuators extends harness.FpExample:
  def name    = "zfltk/valuators"
  def mirrors = Some("examples/upstream/src/main/scala/zfltk/Valuators.scala")

  final case class Ui(win: Window, pack: Widget[fltk.Pack], slider: Widget[fltk.HorNiceSlider], counter: Widget[fltk.Counter])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _       <- Resource.eval(gui.setScheme(Scheme.Gtk))
      win     <- gui.window(400, 300, "Valuators")
      pack    <- win.child { val p = fltk.Pack(0, 0, 400, 300); p.spacing = 40; p }
      slider  <- pack.child(fltk.HorNiceSlider(0, 0, 0, 40, "Slider"))
      _       <- pack.child(fltk.Scrollbar(0, 0, 0, 40, "Scrollbar").withType(fltk.ScrollbarType.HorizontalNice.code))
      counter <- pack.child(fltk.Counter(0, 0, 400, 40, "Counter"))
      _       <- pack.child(fltk.Adjuster(0, 0, 0, 40, "Adjuster"))
      _       <- Resource.eval(win.show)
    yield Ui(win, pack, slider, counter)

  def awaitDone(ui: Ui): IO[Unit] = ui.win.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    gui.exec {
      // A vertical Pack stretches children to its width and stacks them with the spacing.
      val cs = pack.core.children
      val ys = cs.map(_.y)
      assert(cs.forall(_.w == 400), cs.map(_.w).toString)
      assert(ys == Seq(0, 80, 160, 240), ys.toString)
      val s = slider.core
      s.value = 0.25
      s.sliderSize = 0.3f
      assert(s.value == 0.25 && math.abs(s.sliderSize - 0.3) < 1e-6)
      counter.core.value = 3.0
      assert(counter.core.value == 3.0)
    }
