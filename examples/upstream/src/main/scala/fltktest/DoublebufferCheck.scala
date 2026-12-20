package fltktest

import scala.util.Using

import fltk.*
import harness.Find

/** Checks [[Doublebuffer]] from outside: each window's slider sets the
  * number of points of its own star, and the single- and double-buffered
  * windows draw the same picture.
  */
object DoublebufferCheck extends harness.Example:
  def source = harness.Source.fltk("test/doublebuffer.cxx")
  def run(): Unit = _root_.fltktest.Doublebuffer.main(Array.empty)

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
    val w1 = Find.all[SingleWindow].head
    val w2 = Find.all[DoubleWindow].find(_.parent.isDefined).get // (Window is DoubleWindow too)
    def slider(w: Widget): HorSlider =
      Find.all[HorSlider].find(_.parent.exists(_.raw == w.raw)).getOrElse(throw AssertionError(s"no slider in '${w.label}'"))
    val many = whitePixels(w2)
    assert(many > 1000, s"only $many light pixels in the 20-point star")
    slider(w2).value = 3
    slider(w2).doCallback()
    val few = whitePixels(w2)
    assert(few > 0 && few < many / 3, s"3-point star: $few light pixels, 20-point: $many")
    // the other window's star keeps its 20 points
    assert(math.abs(whitePixels(w1) - many) <= many / 10, s"single ${whitePixels(w1)} vs double $many")
    // the single-buffered window draws the same picture
    slider(w1).value = 3
    slider(w1).doCallback()
    assert(math.abs(whitePixels(w1) - few) <= few / 10, s"single ${whitePixels(w1)} vs double $few")
