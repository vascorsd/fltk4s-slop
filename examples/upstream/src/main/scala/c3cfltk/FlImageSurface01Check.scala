package c3cfltk

import fltk.*
import harness.Find

/** Checks [[FlImageSurface01]] from outside: the box shows a 400x300 RGBA
  * image whose white background is transparent and whose text is opaque.
  */
object FlImageSurface01Check extends harness.Example:
  def source = harness.Source.c3Cfltk("examples/fl_image_surface01.c3")
  def run(): Unit = _root_.c3cfltk.FlImageSurface01.main(Array.empty)

  override def selfTest(): Unit =
    val box = Find.all[Frame].head
    val img = box.image.getOrElse(throw AssertionError("no image"))
    assert(img.depth == 4 && img.w == 400 && img.h == 300, s"image ${img.w}x${img.h}x${img.depth}")
    val px     = img.toRgbData
    val alphas = px.indices.by(4).map(i => px(i + 3) & 0xff)
    assert(alphas.head == 0, "the white background isn't transparent")
    assert(alphas.count(_ == 255) > 50, s"${alphas.count(_ == 255)} opaque (text) pixels")
