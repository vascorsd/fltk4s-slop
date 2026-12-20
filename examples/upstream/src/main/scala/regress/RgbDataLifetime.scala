package regress

import scala.util.Using

import fltk.*

/** Pitfall: an RGB image's pixel memory. `RgbImage(array, ...)` must copy
  * (the Scala array can change or be collected); an image drawing from a
  * live [[PixelBuffer]] must not outlive the buffer.
  */
object RgbDataLifetime extends harness.Example:
  def source = harness.Source.regression(
    "RGB data lifetime",
    harness.Ref("cfltk Fl_RGB_Image_new copies, _from_data borrows", harness.Project.Cfltk.url("src/cfl_image.cpp#L142-L169")),
    harness.Ref("go-fltk copies the pixels too", harness.Project.GoFltk.url("image.cxx#L102-L110")),
    harness.Ref("fltkhs pins the vector, then copies the image", harness.Project.Fltkhs.url("src/Graphics/UI/FLTK/LowLevel/RGBImage.chs#L33-L42")),
    harness.Ref("our RgbImage and PixelBuffer", "modules/fltk-core/src/main/scala/fltk/ImageTypes.scala"),
  )

  private var frame: Frame = null
  private var buf: PixelBuffer = null

  def run(): Unit =
    val win = Window().withSize(100, 100).withLabel("RGB data lifetime")
    frame = Frame(0, 0, 100, 100)
    win.end()
    buf = PixelBuffer(100 * 100 * 3)
    buf.fill(0x40.toByte)
    Draw.drawRgb(frame, buf)
    win.show()
    App.run()

  override def selfTest(): Unit =
    // copied: changing the array afterwards doesn't change the image
    val arr = Array.fill[Byte](4 * 2 * 3)(7)
    Using.resource(RgbImage(arr, 4, 2, ColorDepth.Rgb8)) { img =>
      java.util.Arrays.fill(arr, 99.toByte)
      assert(img.toRgbData.forall(_ == 7), s"the image follows the array: ${img.toRgbData.toList}")
    }
    // too little data is refused before C reads past the end
    assert(scala.util.Try(RgbImage(new Array[Byte](10), 4, 2, ColorDepth.Rgb8)).isFailure, "short data accepted")
    // padded rows (lineData) are honoured both ways
    val padded = Array.tabulate[Byte](2 * 8)(i => (if i % 8 < 6 then i else 0).toByte)
    Using.resource(RgbImage(padded, 2, 2, ColorDepth.Rgb8, lineData = 8)) { img =>
      assert(img.toRgbData.toList == List[Byte](0, 1, 2, 3, 4, 5, 8, 9, 10, 11, 12, 13), s"rows: ${img.toRgbData.toList}")
    }
    // bottom-up rows (negative lineData)
    val bottomUp = Array[Byte](1, 1, 1, 2, 2, 2)
    Using.resource(RgbImage(bottomUp, 1, 2, ColorDepth.Rgb8, lineData = -3)) { img =>
      assert(img.toRgbData.toList == List[Byte](2, 2, 2, 1, 1, 1), s"bottom-up: ${img.toRgbData.toList}")
    }

    // live buffer: changes show after uncache()
    val img = RgbImage.fromBuffer(buf, 100, 100, ColorDepth.Rgb8)
    assert(img.toRgbData.forall(_ == 0x40), "buffer content")
    buf.fill(0x11.toByte)
    img.uncache()
    assert(img.toRgbData.forall(_ == 0x11), "image doesn't see buffer changes")
    frame.redraw(); App.flush()

    // closing the buffer closes the images using it; using them is an exception
    buf.close()
    assert(img.isClosed, "image outlived its buffer")
    assert(scala.util.Try(img.toRgbData).failed.toOption.exists(_.isInstanceOf[ImageClosedException]), "closed image used")
    // the frame's draw hook now fails cleanly (reported, not a crash)
    val savedHandler = App.onError
    var seen: List[Throwable] = Nil
    // Keep the expected error ("PixelBuffer was already closed", or an
    // ImageClosedException); anything else goes to the usual handler and,
    // still counted in App.errorCount, fails the run.
    App.onError = t =>
      if t.isInstanceOf[IllegalStateException] && String.valueOf(t.getMessage).endsWith("was already closed") then seen ::= t
      else savedHandler(t)
    try
      frame.redraw(); App.flush()
      assert(seen.nonEmpty, "drawing from a closed buffer wasn't reported")
    finally
      App.errorCount -= seen.length // expected: they don't fail the smoke run
      App.onError = savedHandler
      frame.hide() // nothing left to draw
