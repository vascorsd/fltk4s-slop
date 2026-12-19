package regress

import scala.util.Using

import fltk.*

/** Drawing off screen and reading the pixels back: an [[Offscreen]], an
  * [[ImageSurface]] (also via `Draw.readImage` while it's current) and an
  * [[SvgFileSurface]]. Pitfalls: cfltk's `Fl_capture_window_part` returns
  * the wrong pointer; `fl_read_image` with a NULL buffer returns memory to be
  * freed with `delete[]`; surfaces must be popped before they're deleted.
  */
object OffscreenReadback extends harness.Example:
  def source = harness.Source.regression(
    "offscreen and image-surface readback",
    harness.Ref("cfltk Fl_capture_window_part returns the image's data, not a copy", harness.Project.Cfltk.url("src/cfl_draw.cpp#L623-L629")),
    harness.Ref("FLTK fl_read_image: NULL buffer is allocated with new[]", harness.Project.Fltk.url("src/fl_read_image.cxx#L29-L31")),
    harness.Ref("go-fltk: fl_create_offscreen needs fl_open_display", harness.Project.GoFltk.url("drawings.cxx#L437-L440")),
    harness.Ref("our Offscreen and readback", "modules/fltk-core/src/main/scala/fltk/Draw.scala"),
    harness.Ref("our ImageSurface", "modules/fltk-core/src/main/scala/fltk/Surface.scala"),
  )

  private var win: Window = null
  private var offs: Offscreen = null
  private var box: Frame = null

  def run(): Unit =
    win = Window().withSize(200, 200).withLabel("offscreen readback")
    box = Frame(0, 0, 200, 200)
    win.end()
    win.show()
    App.run()

  private def rgbAt(px: Array[Byte], w: Int, x: Int, y: Int, depth: Int = 3) =
    val i = (y * w + x) * depth
    (px(i) & 0xff, px(i + 1) & 0xff, px(i + 2) & 0xff)

  override def selfTest(): Unit =
    // --- Offscreen: needs a shown window's context
    win.makeCurrent()
    offs = Offscreen(64, 32)
    offs.drawing {
      Draw.rectfWithColor(0, 0, 64, 32, Color.White)
      Draw.rectfWithColor(10, 10, 20, 10, Color.Red)
    }
    // draw it on the window from a draw hook, as FLTK requires
    box.draw { b => offs.copy(b.x, b.y, 64, 32) }
    box.onDelete(() => offs.close())
    win.redraw()
    Draw.captureOffscreen(offs, 64, 32) match
      case Some(img) =>
        val px = try img.toRgbData finally img.close()
        assert(rgbAt(px, 64, 15, 15) == (255, 0, 0), s"offscreen red is ${rgbAt(px, 64, 15, 15)}")
        assert(rgbAt(px, 64, 2, 2) == (255, 255, 255), s"offscreen white is ${rgbAt(px, 64, 2, 2)}")
      case None => throw AssertionError("cannot read back the offscreen")

    // --- ImageSurface: image() and readImage while current
    val screen = fltk.sys.surface.Fl_Surface_Device_surface() // the display, outside drawing
    Using.resource(ImageSurface(40, 20)) { surf =>
      val px = surf.drawing {
        Draw.rectfWithColor(0, 0, 40, 20, Color.Blue)
        Draw.rectfWithColor(0, 0, 10, 10, Color.Green)
        Draw.readImage(0, 0, 40, 20, alpha = 255).getOrElse(throw AssertionError("readImage gave nothing"))
      }
      assert(px.length == 40 * 20 * 4, s"${px.length} bytes")
      assert(rgbAt(px, 40, 5, 5, 4) == (0, 255, 0) && (px((5 * 40 + 5) * 4 + 3) & 0xff) == 255, s"green corner (RGBA) is ${px.slice((5 * 40 + 5) * 4, (5 * 40 + 5) * 4 + 4).map(_ & 0xff).toList}, first ${px.take(8).map(_ & 0xff).toList}")
      Using.resource(surf.image()) { img =>
        val d = img.toRgbData
        assert(img.w == 40 && img.h == 20 && img.depth == 3, s"image ${img.w}x${img.h}x${img.depth}")
        assert(rgbAt(d, 40, 30, 15) == (0, 0, 255), s"blue part is ${rgbAt(d, 40, 30, 15)}")
      }
      // an unbalanced push is undone by close (FLTK would draw to a deleted surface)
      SurfaceDevice.pushCurrent(surf)
    }
    // drawing goes to the screen again
    assert(fltk.sys.surface.Fl_Surface_Device_surface() == screen, "after close, the closed surface's push is still in effect")

    // --- SvgFileSurface: a widget drawn to an SVG file
    val f = java.io.File.createTempFile("fltk-regress", ".svg")
    try
      Using.resource(SvgFileSurface(200, 200, f.getPath))(_.draw(box))
      val text = String(java.nio.file.Files.readAllBytes(f.toPath), "UTF-8")
      assert(text.contains("<svg") && text.contains("</svg>"), s"not an SVG: ${text.take(80)}")
    finally { val _ = f.delete() }
    // an unwritable path is an exception, not a NULL FILE* in FLTK
    val bad = scala.util.Try(SvgFileSurface(10, 10, "/nonexistent-dir/x.svg"))
    assert(bad.isFailure, "SVG surface on an unwritable path")
