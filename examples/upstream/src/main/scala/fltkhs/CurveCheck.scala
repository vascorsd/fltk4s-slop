package fltkhs

import scala.util.Using

import fltk.*
import harness.Find

/** Checks [[Curve]] from outside, on its drawing: a filled curve with a red
  * outline, and the points toggle draws white points instead, unfilled.
  */
object CurveCheck extends harness.Example:
  def source = harness.Source.fltkhs("c-examples/curve.c", harness.Source.fltk("test/curve.cxx"))
  def run(): Unit = _root_.fltkhs.Curve.main(Array.empty)

  /** How many pixels of each colour the widget has, drawn offscreen. */
  private def colours(d: Widget): Map[(Int, Int, Int), Int] =
    Using.resource(ImageSurface(d.w, d.h)) { surf =>
      surf.draw(d)
      Using.resource(surf.image())(_.toRgbData.grouped(3).map(p => (p(0) & 0xff, p(1) & 0xff, p(2) & 0xff)).toSeq.groupMapReduce(identity)(_ => 1)(_ + _))
    }

  // lines are antialiased on some platforms: count colours loosely
  private def reddish(m: Map[(Int, Int, Int), Int]) = m.collect { case ((r, g, b), n) if r > 150 && g < 100 && b < 100 => n }.sum
  private def white(m: Map[(Int, Int, Int), Int])   = m.collect { case ((r, g, b), n) if r > 240 && g > 240 && b > 240 => n }.sum

  override def selfTest(): Unit =
    val d      = Find.all[CustomWidget].head
    val filled = colours(d)
    assert(reddish(filled) > 50, s"no red curve: ${filled.toSeq.sortBy(-_._2).take(6)}")
    assert(white(filled) > 1000, "curve not filled")
    val toggle = Find.labelled[ToggleButton]("points")
    toggle.value = true
    toggle.doCallback()
    val dotted = colours(d)
    assert(reddish(dotted) == 0 && white(dotted) < white(filled), "points mode still fills / draws red")
