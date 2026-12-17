package regress

import scala.util.Using

import fltk.*

/** Every loader returns its typed image or throws ImageLoadException.
  * Pitfalls: FLTK's `fail()` is always -1 for XBM bitmaps (depth 0), so a
  * good XBM must still load; a missing or garbage file must be an
  * exception, not a NULL or a half-built image.
  */
object ImageLoaders extends harness.Example:
  def source = harness.Source.regression(
    "typed image loaders (XBM, ICO, GIF, XPM, PNM, JPEG/PNG data, tiled)",
    harness.Ref("FLTK Fl_Image::fail(): non-zero for depth 0 (bitmaps)", harness.Project.Fltk.url("src/Fl_Image.cxx#L203-L212")),
    harness.Ref("our loaders and ImageLoadException", "modules/fltk-core/src/main/scala/fltk/Image.scala"),
  )

  private var frame: Frame = null

  def run(): Unit =
    val win = Window().withSize(200, 200).withLabel("image loaders")
    frame = Frame(0, 0, 200, 200)
    win.end()
    win.show()
    App.run()

  private def bytes(name: String) = java.nio.file.Files.readAllBytes(java.io.File(harness.Assets(name)).toPath)
  private def fails(what: String)(f: => Image): Unit =
    val r = scala.util.Try(f)
    r.foreach(_.close())
    assert(r.failed.toOption.exists(_.isInstanceOf[ImageLoadException]), s"$what: $r")

  override def selfTest(): Unit =
    Using.resource(XbmImage.load(harness.Assets("ew.xbm")))(i => assert(i.w == 16 && i.h == 16, s"xbm ${i.w}x${i.h}"))
    Using.resource(IcoImage.load(harness.Assets("sudoku.ico")))(i => assert(i.w == 32 && i.h == 32, s"ico ${i.w}x${i.h}"))
    Using.resource(IcoImage.fromData(bytes("sudoku.ico")))(i => assert(i.w == 32, s"ico data ${i.w}"))
    Using.resource(GifImage.load(harness.Assets("fluid.animated.gif")))(i => assert(i.w == 96, s"gif ${i.w}"))
    Using.resource(GifImage.fromData(bytes("fluid.animated.gif")))(i => assert(i.h == 96, s"gif data ${i.h}"))
    Using.resource(XpmImage.load(harness.Assets("tile.xpm")))(i => assert(i.w > 0 && i.h > 0, s"xpm ${i.w}x${i.h}"))
    Using.resource(PngImage.fromData(bytes("img.png")))(i => assert(i.w == 466 && i.depth == 2, s"png data ${i.w}x${i.depth}"))
    Using.resource(JpegImage.fromData(bytes("calc.jpg")))(i => assert(i.w == 501 && i.h == 657, s"jpeg data ${i.w}x${i.h}"))

    // PNM written here: a 2x1 PPM, red then blue
    val ppm = java.io.File.createTempFile("fltk-regress", ".ppm")
    try
      java.nio.file.Files.write(ppm.toPath, "P6\n2 1\n255\n".getBytes ++ Array[Byte](-1, 0, 0, 0, 0, -1))
      Using.resource(PnmImage.load(ppm.getPath)) { i =>
        assert(i.toRgbData.toList == List[Byte](-1, 0, 0, 0, 0, -1), s"ppm ${i.toRgbData.toList}")
      }
    finally { val _ = ppm.delete() }

    // pixmaps convert to RGBA; tiles fill an area
    Using.resource(XpmImage.load(harness.Assets("tile.xpm"))) { xpm =>
      Using.resource(xpm.toRgb)(rgb => assert(rgb.depth == 4 && rgb.w == xpm.w, s"xpm to rgb: ${rgb.w}x${rgb.depth}"))
      Using.resource(TiledImage(xpm, 200, 200)) { t =>
        frame.image = Some(t)
        assert(t.w == 200 && t.h == 200, s"tiled ${t.w}x${t.h}")
      }
    }
    frame.redraw(); App.flush()

    // failures are exceptions
    fails("missing file")(PngImage.load("/nonexistent.png"))
    fails("PNG garbage")(PngImage.fromData(Array[Byte](1, 2, 3, 4)))
    fails("JPEG garbage")(JpegImage.fromData(Array.fill[Byte](64)(7)))
    fails("GIF garbage")(GifImage.fromData(Array.fill[Byte](64)(7)))
    fails("not an XBM")(XbmImage.load(harness.Assets("img.png")))
    fails("empty data")(PngImage.fromData(Array.emptyByteArray))
    fails("bad XPM header")(Pixmap(Seq("x y z", "a c #000000")))

    // shared images: two handles, each released once
    val a = SharedImage.load(harness.Assets("img.png"))
    val b = SharedImage.load(harness.Assets("img.png"))
    a.close(); a.close() // idempotent
    assert(!b.isClosed && b.w == 466, "closing one handle broke the other")
    b.close()
