// Ported from cfltk-c3-binding `examples/fl_image_surface01.c3`
//   https://github.com/LukyGuyLucky/cfltk-c3-binding-/blob/d892e85403dce52c04fb0f4213aa07310197817b/examples/fl_image_surface01.c3
//   Copyright (c) 2025 LukyGuyLucky. MIT: examples/upstream/licenses/c3-cfltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/c3cfltk/FlImageSurface01.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package c3cfltk

import cats.effect.{IO, Resource}
import scala.util.Using

import fltk.effect.*
import fltk.{ColorDepth, Draw, Image, ImageSurface, RgbImage}

/** c3-cfltk examples/fl_image_surface01.c3 (MIT, (c) 2025 LukyGuyLucky):
  * text drawn on an ImageSurface, white made transparent, shown in a box.
  * The transparency is a pure function of the pixels.
  */
object FlImageSurface01 extends harness.FpExample:
  def name    = "c3cfltk/fl_image_surface01"
  def mirrors = Some("examples/upstream/src/main/scala/c3cfltk/FlImageSurface01.scala")

  def getImage(w: Int, h: Int): RgbImage =
    Using.resource(ImageSurface(w, h)) { imgSurf =>
      imgSurf.drawing {
        // white is the mask colour, see transparent
        Draw.setDrawColor(Color.White)
        Draw.rectf(0, 0, w, h)
        Draw.setDrawColor(Color.Black)
        Draw.setFont(Font.HelveticaBold, 20)
        Draw.drawText("Hello", 100, 100)
      }
      imgSurf.image()
    }

  /** RGB pixels to RGBA: white transparent, everything else opaque. */
  def transparent(rgb: Array[Byte]): Array[Byte] =
    rgb.grouped(3).flatMap { p =>
      val white = p(0) == -1 && p(1) == -1 && p(2) == -1
      p :+ (if white then 0 else 255).toByte // transparent white, opaque text
    }.toArray

  final case class Ui(win: Widget[fltk.DoubleWindow], box: Frame)

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _   <- Resource.eval(gui.exec(Image.registerImages()))
      win <- gui.window(fltk.DoubleWindow(100, 100, 400, 300, "fl_image_surface01"))
      box <- win.child {
               val box = fltk.Frame(0, 0, 400, 300)
               Using.resource(getImage(box.w, box.h)) { image =>
                 Using.resource(RgbImage(transparent(image.toRgbData), image.dataW, image.dataH, ColorDepth.Rgba8)) { t =>
                   box.image = Some(t) // the box keeps a copy
                 }
               }
               box
             }
      _   <- Resource.eval(win.show)
    yield Ui(win, box)

  def awaitDone(ui: Ui): IO[Unit] = ui.win.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    ui.box.exec { box =>
      val img = box.image.getOrElse(throw AssertionError("no image"))
      assert(img.depth == 4 && img.w == 400 && img.h == 300, s"image ${img.w}x${img.h}x${img.depth}")
      val px     = img.toRgbData
      val alphas = px.indices.by(4).map(i => px(i + 3) & 0xff)
      assert(alphas.head == 0, "the white background isn't transparent")
      assert(alphas.count(_ == 255) > 50, s"${alphas.count(_ == 255)} opaque (text) pixels")
    }
