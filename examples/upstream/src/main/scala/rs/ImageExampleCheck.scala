package rs

import fltk.*
import harness.Find

/** Checks [[ImageExample]] from outside: the frame's image is scaled to fit
  * 200x200 without resampling, and is the pooled image every load gives.
  */
object ImageExampleCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/image.rs")
  def run(): Unit = _root_.rs.ImageExample.main(Array.empty)

  override def selfTest(): Unit =
    val img = Find.all[Frame].head.image.getOrElse(throw AssertionError("no image"))
    // 501x657 scaled proportionally into 200x200
    assert(img.h == 200 && (img.w - 152).abs <= 1, s"image is ${img.w}x${img.h}")
    assert(img.dataW == 501 && img.dataH == 657, s"data is ${img.dataW}x${img.dataH} (the copy was resampled)")
    // the cache gives every load of the file the pooled image the frame shows
    // (the pool knows it by the name the program used)
    val a = SharedImage.load("assets/calc.jpg")
    val b = SharedImage.load("assets/calc.jpg")
    try assert(a.raw == b.raw && a.raw == img.raw, s"not one pooled image: $a, $b, $img")
    finally { a.close(); b.close() }
