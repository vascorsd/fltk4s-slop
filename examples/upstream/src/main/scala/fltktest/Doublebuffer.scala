// Ported from FLTK `test/doublebuffer.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/doublebuffer.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import scala.util.Using

import fltk.*

/** FLTK test/doublebuffer.cxx: the same slow drawing (a star of n points,
  * every point joined to every other) in a single-buffered and a
  * double-buffered window, each with a slider for n; the single-buffered one
  * flickers while redrawing.
  */
object Doublebuffer extends harness.Example:
  def source = harness.Source.fltk("test/doublebuffer.cxx")

  // this purposely draws each line 10 times to be slow:
  def star(w: Int, h: Int, n: Int): Unit =
    Draw.pushMatrix()
    Draw.translate(w / 2, h / 2)
    Draw.scale(w / 2, h / 2)
    for i <- 0 until n; j <- i + 1 until n do /* for (int k=0; k<10; k++) */
      Draw.beginLine()
      Draw.vertex(math.cos(2 * math.Pi * i / n + .1), math.sin(2 * math.Pi * i / n + .1))
      Draw.vertex(math.cos(2 * math.Pi * j / n + .1), math.sin(2 * math.Pi * j / n + .1))
      Draw.endLine()
    Draw.popMatrix()

  val sides = Array(20, 20)

  def sliderCb(o: HorSlider, v: Int): Unit =
    sides(v) = o.value.toInt
    o.parent.foreach(_.redraw())

  def badDraw(w: Int, h: Int, which: Int): Unit =
    Draw.setDrawColor(Color.Black); Draw.rectf(0, 0, w, h)
    Draw.setDrawColor(Color.White); star(w, h, sides(which))

  private var w1: SingleWindow = null
  private var w2: DoubleWindow = null
  private var slider0: HorSlider = null
  private var slider1: HorSlider = null

  /** single_blink_window / double_blink_window: draw() is bad_draw() plus the slider. */
  private def blink[W <: WindowExt & GroupExt](w: W, which: Int): W =
    w.draw(w => { badDraw(w.w, w.h, which); w.child(0).foreach(w.drawChild) }, superDraw = false)
    w.resizable(w)
    w

  private def slider(which: Int): HorSlider =
    val s = HorSlider(20, 370, 360, 25)
    s.setRange(2, 30)
    s.setStep(1)
    s.value = sides(0)
    s.setCallback(sliderCb(_, which))
    s

  def run(): Unit =
    val w01 = Window(420, 420, "Fl_Single_Window"); w01.box = BoxType.FlatBox
    w1 = blink(SingleWindow(10, 10, 400, 400, "Fl_Single_Window"), 0)
    w1.box = BoxType.FlatBox; w1.color = Color.Black // w1.position(100,200)
    slider0 = slider(0)
    w1.end()
    w01.end()

    val w02 = Window(420, 420, "Fl_Double_Window"); w02.box = BoxType.FlatBox
    w2 = blink(DoubleWindow(10, 10, 400, 400, "Fl_Double_Window"), 1)
    w2.box = BoxType.FlatBox; w2.color = Color.Black // w2.position(600,200)
    slider1 = slider(1)
    w2.end()
    w02.end()

    w01.show()
    w1.show()
    w02.show()
    w2.show()
    App.run()

  /** Light pixels (lines) above the slider, the window drawn offscreen. */
  private def whitePixels(w: Widget): Int =
    Using.resource(ImageSurface(w.w, w.h)) { surf =>
      surf.draw(w)
      Using.resource(surf.image()) { img =>
        val px = img.toRgbData
        (0 until img.w * 360).count(i => (0 until 3).forall(c => (px(3 * i + c) & 0xff) > 128))
      }
    }

  override def selfTest(): Unit =
    val many = whitePixels(w2)
    assert(many > 1000, s"only $many light pixels in the 20-point star")
    slider1.value = 3
    slider1.doCallback()
    assert(sides(1) == 3 && sides(0) == 20)
    val few = whitePixels(w2)
    assert(few > 0 && few < many / 3, s"3-point star: $few light pixels, 20-point: $many")
    // the single-buffered window draws the same picture
    slider0.value = 3
    slider0.doCallback()
    assert(math.abs(whitePixels(w1) - few) <= few / 10, s"single ${whitePixels(w1)} vs double $few")
