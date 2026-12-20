package fltkhs

import scala.util.Using

import fltk.*
import harness.Find

/** Checks [[Arc]] from outside, on its drawing: a white ring around a hole,
  * and the R slider changes the radius.
  */
object ArcCheck extends harness.Example:
  def source = harness.Source.fltkhs("c-examples/arc.c", harness.Source.fltk("test/arc.cxx"))
  def run(): Unit = _root_.fltkhs.Arc.main(Array.empty)

  /** (r, g, b) at widget-relative (x, y), drawn offscreen. */
  private def pixelAt(d: Widget, x: Int, y: Int): (Int, Int, Int) =
    Using.resource(ImageSurface(d.w, d.h)) { surf =>
      surf.draw(d)
      Using.resource(surf.image()) { img =>
        val px = img.toRgbData
        val i  = (y * img.w + x) * 3
        (px(i) & 0xff, px(i + 1) & 0xff, px(i + 2) & 0xff)
      }
    }

  override def selfTest(): Unit =
    val d = Find.all[CustomWidget].head
    // inside the ring (between radius 20 and 50): white; the hole: background
    assert(pixelAt(d, 140 + 35, 140) == (255, 255, 255), s"ring is ${pixelAt(d, 175, 140)}")
    assert(pixelAt(d, 140, 140) != (255, 255, 255), "the hole is filled")
    // a slider drives the drawing: radius 30 leaves (175, 140) outside the ring
    val r = Find.labelled[HorValueSlider]("R")
    r.value = 30
    r.doCallback()
    assert(pixelAt(d, 140 + 35, 140) != (255, 255, 255), "radius change not drawn")
