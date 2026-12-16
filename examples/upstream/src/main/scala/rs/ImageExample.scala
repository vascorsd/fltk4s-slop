package rs

import fltk.*

/** fltk-rs examples/image.rs: a SharedImage as a label image, scaled after
  * it was set. (Named ImageExample: an `rs.Image` would clash with `fltk.Image`.)
  */
object ImageExample extends harness.Example:
  def source = "fltk-rs/fltk/examples/image.rs"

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
