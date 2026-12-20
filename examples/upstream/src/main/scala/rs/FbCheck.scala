package rs

import scala.util.Using

import fltk.*
import harness.Find

/** Checks [[Fb]] from outside, on the window drawn offscreen: a purple
  * circle of radius 64 on a dark background, and it moves.
  */
object FbCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/fb.rs")
  def run(): Unit = _root_.rs.Fb.main(Array.empty)

  /** The window drawn offscreen: the corner pixel, and the number and
    * centre of the circle's pixels (0xac00e6, give or take colour management).
    */
  private def look(): ((Int, Int, Int), Int, (Int, Int)) =
    val win = Find.window
    Using.resource(ImageSurface(win.w, win.h)) { surf =>
      surf.draw(win)
      Using.resource(surf.image()) { img =>
        val (iw, ih, d) = (img.dataW, img.dataH, img.depth)
        val px          = img.toRgbData
        def at(x: Int, y: Int) = { val i = (y * iw + x) * d; (px(i) & 0xff, px(i + 1) & 0xff, px(i + 2) & 0xff) }
        def near(c: (Int, Int, Int), r: Int, g: Int, b: Int) = (c._1 - r).abs < 25 && (c._2 - g).abs < 25 && (c._3 - b).abs < 25
        var (n, sx, sy) = (0, 0L, 0L)
        for y <- 0 until ih; x <- 0 until iw do
          if near(at(x, y), 0xac, 0x00, 0xe6) then { n += 1; sx += x; sy += y }
        (at(0, 0), n, if n == 0 then (-1, -1) else ((sx / n).toInt, (sy / n).toInt))
      }
    }

  private var first: (Int, Int) = (-1, -1)

  override def selfTest(): Unit = first = look()._3

  override def finalCheck(): Unit =
    val (corner, n, centre) = look()
    assert((corner._1 - 0x26).abs < 25 && corner._2 < 25 && (corner._3 - 0x33).abs < 25, s"corner is $corner")
    // π 64² ≈ 12868 pixels
    assert(n > 12000 && n < 13800, s"$n circle pixels")
    assert(first._1 >= 0 && centre != first, s"the circle didn't move: at $first, then $centre")
