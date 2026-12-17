// Ported from cfltk-c3-binding `examples/fl_image_surface01.c3`
//   https://github.com/LukyGuyLucky/cfltk-c3-binding-/blob/d892e85403dce52c04fb0f4213aa07310197817b/examples/fl_image_surface01.c3
//   Copyright (c) 2025 LukyGuyLucky. MIT: examples/upstream/licenses/c3-cfltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package c3cfltk

import scala.util.Using

import fltk.*

/** c3-cfltk examples/fl_image_surface01.c3 (MIT, (c) 2025 LukyGuyLucky):
  * text drawn on an ImageSurface, white made transparent, shown in a box.
  *
  * The C3 original inserts each alpha byte one channel late (its loop adds
  * it before the *next* pixel's red), deletes the surface before popping it,
  * and leaks the RGBA buffer; this port does what it means to.
  */
object FlImageSurface01 extends harness.Example:
  def source = harness.Source.c3Cfltk("examples/fl_image_surface01.c3")

  def getImage(w: Int, h: Int): RgbImage =
    Using.resource(ImageSurface(w, h)) { imgSurf =>
      imgSurf.drawing {
        // white is the mask colour, see getTransparentImage
        Draw.setDrawColor(Color.White)
        Draw.rectf(0, 0, w, h)
        Draw.setDrawColor(Color.Black)
        Draw.setFont(Font.HelveticaBold, 20)
        Draw.drawText("Hello", 100, 100)
      }
      imgSurf.image()
    }

  def getTransparentImage(image: RgbImage): RgbImage =
    val data = image.toRgbData // depth 3
    val n    = image.dataW * image.dataH
    val out  = new Array[Byte](n * 4)
    for i <- 0 until n do
      System.arraycopy(data, i * 3, out, i * 4, 3)
      val white = data(i * 3) == -1 && data(i * 3 + 1) == -1 && data(i * 3 + 2) == -1
      out(i * 4 + 3) = (if white then 0 else 255).toByte // transparent white, opaque text
    RgbImage(out, image.dataW, image.dataH, ColorDepth.Rgba8)

  private var box: Frame = null

  def run(): Unit =
    Image.registerImages()
    val win = DoubleWindow(100, 100, 400, 300, "fl_image_surface01")
    box = Frame(0, 0, 400, 300)
    win.end()
    Using.resource(getImage(box.w, box.h)) { image =>
      Using.resource(getTransparentImage(image))(t => box.image = Some(t)) // the box keeps a copy
    }
    win.show()
    App.run()

  override def selfTest(): Unit =
    val img = box.image.getOrElse(throw AssertionError("no image"))
    assert(img.depth == 4 && img.w == 400 && img.h == 300, s"image ${img.w}x${img.h}x${img.depth}")
    val px     = img.toRgbData
    val alphas = px.indices.by(4).map(i => px(i + 3) & 0xff)
    assert(alphas.head == 0, "the white background isn't transparent")
    assert(alphas.count(_ == 255) > 50, s"${alphas.count(_ == 255)} opaque (text) pixels")
