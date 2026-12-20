package rs

import scala.util.Using

import fltk.*
import harness.Find

/** Checks [[RoundedImages]] from outside: four boxes, each drawing the image
  * in its own colour depth (gray, RGB), with corners covered by the ring.
  */
object RoundedImagesCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/rounded_images.rs")
  def run(): Unit = _root_.rs.RoundedImages.main(Array.empty)

  /** Box `f` drawn offscreen: its RGB bytes, and the image's width. */
  private def render(f: Frame): (Array[Byte], Int) =
    Using.resource(ImageSurface(f.w, f.h)) { surf =>
      surf.draw(f)
      Using.resource(surf.image())(img => (img.toRgbData, img.w))
    }

  private def at(px: Array[Byte], w: Int, x: Int, y: Int): (Int, Int, Int) =
    val i = (y * w + x) * 3
    (px(i) & 0xff, px(i + 1) & 0xff, px(i + 2) & 0xff)

  override def selfTest(): Unit =
    val boxes = Find.all[Frame]
    assert(boxes.size == 4 && boxes.forall(_.w > 0), s"box widths ${boxes.map(_.w)}")
    // each box drew its own depth: the picture's red "CE" key (at (36, 76) of
    // a box) is gray in the gray (depth 1) box and red in the RGB (depth 3) one
    val (gray, gw) = render(boxes(0))
    val (r, g, b)  = at(gray, gw, 36, 76)
    assert(r == g && g == b && r < 150, s"gray box: the red key is ($r, $g, $b)")
    val (rgb, cw)    = render(boxes(2))
    val (r2, g2, b2) = at(rgb, cw, 36, 76)
    assert(r2 > 150 && g2 < 80 && b2 < 80, s"RGB box: the red key is ($r2, $g2, $b2)")
    // the corners are covered by the ring (the frame's near-black colour: FLTK maps background(0, 0, 0) to (1, 1, 1))
    assert(gray.take(3).forall(b => (b & 0xff) <= 8), s"corner pixel is ${gray.take(3).toList}")
