package fltkexamples

import fltk.*
import harness.Find

/** Checks [[AnimgifimageSimple]] from outside: the box shows a playing
  * animation of several frames, scaled to fit the box, which keeps its size.
  */
object AnimgifimageSimpleCheck extends harness.Example:
  def source = harness.Source.fltk("examples/animgifimage-simple.cxx")
  def run(): Unit = _root_.fltkexamples.AnimgifimageSimple.main(Array.empty)

  override def selfTest(): Unit =
    val canvas = Find.labelled[Frame]("Hello from FLTK GIF-animation!")
    val animgif = canvas.image match
      case Some(a: AnimGifImage) => a
      case other                 => throw AssertionError(s"the canvas doesn't show the animation: $other")
    assert(animgif.isAnimated && animgif.playing, s"animated ${animgif.isAnimated}, playing ${animgif.playing}")
    // DONT_RESIZE_CANVAS: the box keeps its size; the animation is scaled to fit it
    assert(canvas.w == 360 && canvas.h == 220, s"canvas resized to ${canvas.w}x${canvas.h}")
    val (iw, ih) = (animgif.w, animgif.h)
    assert(iw <= 360 && ih <= 220 && (iw == 360 || ih == 220), s"animation is ${iw}x$ih, not fitted to 360x220")
    // proportional: same aspect ratio as the GIF
    val (dw, dh) = (animgif.dataW, animgif.dataH)
    assert(math.abs(iw.toDouble / ih - dw.toDouble / dh) < 0.05, s"${iw}x$ih vs ${dw}x$dh")
    assert(Iterator.from(0).takeWhile(animgif.delay(_) > 0).size > 1, "fewer than two frames")
