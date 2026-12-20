package rs

import fltk.*
import harness.Find

/** Checks [[Animations]] from outside: the pixmap is scaled to 200x136, a
  * short XPM is refused, and the frame moves right in 5 px steps until it
  * crosses x = 260, then stays.
  */
object AnimationsCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/animations.rs")
  def run(): Unit = _root_.rs.Animations.main(Array.empty)

  // From x = -200 in 5 px steps every 16 ms, it stops at x = 265 after 93
  // moves, about 1.5 s: give the smoke test time to see it stop.
  override def minSmokeSeconds: Double = 2.5

  private var frame: Frame = null

  override def selfTest(): Unit =
    frame = Find.all[Frame].head
    val img = frame.image.getOrElse(throw AssertionError("no image"))
    assert(img.w == 200 && img.h == 136, s"pixmap is ${img.w}x${img.h}, expected 200x136 (50x34 scaled)")
    // a header that promises more lines than given is refused, not read past the end
    val short = scala.util.Try(Pixmap(_root_.rs.Animations.Pxm.take(10)))
    assert(short.failed.toOption.exists(_.isInstanceOf[ImageLoadException]), s"short XPM: $short")
    assert(frame.x < 265 && (frame.x + 200) % 5 == 0, s"x = ${frame.x} at the start")

  override def finalCheck(): Unit =
    // it stopped right after crossing x = 260: (265 - -200) / 5 = 93 moves;
    // had the timer gone on, it would be past 265 by now
    assert(frame.x == 265, s"x = ${frame.x}, expected 265")
