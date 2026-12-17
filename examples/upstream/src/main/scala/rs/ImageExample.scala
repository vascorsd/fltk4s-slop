// Ported from fltk-rs `fltk/examples/image.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/image.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/image.rs: a SharedImage as a label image, scaled after
  * it was set. (Named ImageExample: an `rs.Image` would clash with `fltk.Image`.)
  */
object ImageExample extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/image.rs")

  private var frame: Frame = null

  def run(): Unit =
    App.setScheme(Scheme.Gleam)
    val wind = Window().withSize(400, 300)
    frame = Frame().sizeOfParent()

    val image = SharedImage.load(harness.Assets("calc.jpg"))
    frame.image = Some(image) // a copy: the frame owns it
    image.close()
    frame.image.get.scale(200, 200, proportional = true, canExpand = true)

    // To remove an image:
    // frame.image = None

    wind.end()
    wind.makeResizable(true)
    wind.show()
    App.run()

  override def selfTest(): Unit =
    val img = frame.image.getOrElse(throw AssertionError("no image"))
    // 501x657 scaled proportionally into 200x200
    assert(img.h == 200 && (img.w - 152).abs <= 1, s"image is ${img.w}x${img.h}")
    assert(img.dataW == 501 && img.dataH == 657, s"data is ${img.dataW}x${img.dataH} (the copy was resampled)")
    // the cache gives the same pixels to a second load
    val a = SharedImage.load(harness.Assets("calc.jpg"))
    val b = SharedImage.load(harness.Assets("calc.jpg"))
    try assert(a.toRgbData.sameElements(b.toRgbData), "shared loads differ")
    finally { a.close(); b.close() }
