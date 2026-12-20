package fltktest

import scala.util.Using

import fltk.*
import harness.Find

/** Checks [[Animated]] from outside, sampling the window as it animates:
  * the clip and source offset hide the image's black corner, the sphere fades
  * from invisible to opaque black, and the half transparent blue blob passes.
  */
object AnimatedCheck extends harness.Example:
  def source = harness.Source.fltk("test/animated.cxx")
  def run(): Unit = _root_.fltktest.Animated.main(Array.empty)
  // a full fade in and out of the sphere takes 48 frames at 24 a second
  override def minSmokeSeconds = 2.5

  private type Rgb = (Int, Int, Int)
  private val bg      = (142, 0, 0)
  private var corner  = List.empty[Rgb] // window (6, 6)
  private var sphere  = List.empty[Rgb] // the sphere's center: image (128, 50) is drawn at (123, 45)
  private var blob    = List.empty[Rgb] // image (128, 210), where the blob passes

  /** The window drawn offscreen, as it is now: pixels at `points`. */
  private def pixels(win: Widget, points: (Int, Int)*): Seq[Rgb] =
    Using.resource(ImageSurface(win.w, win.h)) { surf =>
      surf.draw(win)
      Using.resource(surf.image()) { im =>
        val px = im.toRgbData
        points.map { (x, y) =>
          val i = (y * im.w + x) * 3
          (px(i) & 0xff, px(i + 1) & 0xff, px(i + 2) & 0xff)
        }
      }
    }

  override def selfTest(): Unit =
    val win     = Find.window
    var samples = 0
    App.repeat(0.03) { t =>
      val Seq(c, s, b) = pixels(win, (6, 6), (123, 45), (123, 2 * 256 / 3 - 5 + 40))
      corner ::= c; sphere ::= s; blob ::= b
      samples += 1
      if samples >= 66 then t.cancel() // ~2 s
    }

  override def finalCheck(): Unit =
    assert(sphere.size > 30, s"only ${sphere.size} samples")
    // the source offset (5, 5) and the clip hide the black box at the image's corner
    assert(corner.forall(_ == bg), s"corner is ${corner.distinct}")
    // the sphere's center is black with the frame's alpha: from fully
    // transparent (frame 0) to opaque (frame 24), so the frames do change
    assert(sphere.forall((_, g, b) => g == 0 && b == 0), s"sphere is ${sphere.distinct}")
    val reds = sphere.map(_._1)
    assert(reds.min < 30 && reds.max > 110, s"sphere's red goes from ${reds.min} to ${reds.max}")
    // the blob is half transparent blue over the background, and moves on
    assert(blob.exists((r, g, b) => r > 40 && r < 120 && g == 0 && b > 10 && b < 60), s"blob is ${blob.distinct}")
    assert(blob.contains(bg), s"the blob never left: ${blob.distinct}")
