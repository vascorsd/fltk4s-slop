// Ported from fltk-rs `fltk/examples/hello_svg.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/hello_svg.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import scala.util.Using

import fltk.*

/** fltk-rs examples/hello_svg.rs: an SVG from a file as a label image, one
  * from a string as the window icon.
  *
  * Deviation: the label image is scaled after it is set, not before.
  */
object HelloSvg extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/hello_svg.rs")

  private val Image2 = """<svg viewBox="0 0 100 100">
<circle fill="red" cx="50" cy="50" r="20"></circle>
</svg>"""

  private var frame: Frame = null

  def run(): Unit =
    App.setScheme(Scheme.Gleam)
    val wind = Window(100, 100, 400, 300, "Hello from rust")
    frame = Frame().withSize(360, 260).centerOfParent()
    frame.box = BoxType.EngravedBox
    Using.resource(SvgImage.load(harness.Assets("RustLogo.svg"))) { image1 =>
      frame.image = Some(image1) // the frame keeps a copy
      // scaled after setting (upstream scales first): the copy of a scaled image
      // would be rasterized at the drawing size, losing HiDPI detail
      frame.image.get.scale(200, 200, proportional = true, canExpand = true)
    }
    wind.makeResizable(true)
    wind.end()
    wind.show()
    // FLTK copies window icons
    Using.resource(SvgImage.fromData(Image2))(icon => wind.setIcon(icon)) // converted to RGB, FLTK keeps a copy
    App.run()

  override def selfTest(): Unit =
    val img = frame.image.getOrElse(throw AssertionError("frame has no image"))
    assert(math.max(img.w, img.h) == 200, s"image is ${img.w}x${img.h}, expected to fit 200x200")
    assert(img.isInstanceOf[SvgImage], s"image is $img")
    // the from-string SVG parses and rasterizes
    Using.resource(SvgImage.fromData(Image2)) { s =>
      s.normalize()
      assert(s.w == 100 && s.h == 100 && s.depth == 4, s"string SVG is ${s.w}x${s.h}x${s.depth}")
    }
    // a bad document is an exception, not a crash
    val bad = scala.util.Try(SvgImage.fromData("not svg"))
    assert(bad.isFailure, "bad SVG loaded")
