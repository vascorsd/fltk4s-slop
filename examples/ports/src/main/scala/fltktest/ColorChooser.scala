// Ported from FLTK `test/color_chooser.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/color_chooser.cxx
//   Copyright 1998-2018 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import scala.util.Using

import fltk.*

/** FLTK test/color_chooser.cxx: pick the background color with
  * `fl_show_colormap()` (the 256-color palette) or `fl_color_chooser()` (an
  * RGB/HSV dialog); also shows an RGB gradient image and the gray ramp.
  */
object ColorChooser:
  val width  = 100
  val height = 100

  def makeImage(): Array[Byte] =
    val image = new Array[Byte](3 * width * height)
    var p = 0
    for y <- 0 until height do
      val yy = y.toDouble / (height - 1)
      for x <- 0 until width do
        val xx = x.toDouble / (width - 1)
        image(p) = (255 * ((1 - xx) * (1 - yy))).toInt.toByte; p += 1 // red in upper-left
        image(p) = (255 * ((1 - xx) * yy)).toInt.toByte; p += 1       // green in lower-left
        image(p) = (255 * (xx * yy)).toInt.toByte; p += 1             // blue in lower-right
    image

  /** class Pens: a box drawn with every color in the gray ramp. */
  private def pens(x: Int, y: Int, w: Int, h: Int, l: String): Frame =
    val p = Frame(x, y, w, h, l)
    p.draw({ p =>
      // use every color in the gray ramp:
      for i <- 0 until 3 * 8 do
        Draw.setDrawColor(Color(Color.Gray0.code + i)) // FL_GRAY_RAMP + i
        Draw.line(p.x + i, p.y, p.x + i, p.y + p.h)
    }, superDraw = false)
    p

  private var c: Color = Color.Background // FL_GRAY
  private val fullcolorCell = Color(16)   // FL_FREE_COLOR
  private var hint: Frame = null

  def cb1(b: Frame): Unit =
    c = Dialog.showColormap(c)
    b.color = c
    hint.labelColor = Color.Black.contrast(c) // fl_contrast(FL_BLACK, c)
    b.parent.foreach(_.redraw())

  def cb2(bx: Frame): Unit =
    Dialog.colorChooser("New color:", ColorMode.Hsv, c.toRgb) match
      case None => ()
      case Some((r, g, b)) =>
        c = fullcolorCell
        App.setColor(fullcolorCell, r, g, b)
        bx.color = fullcolorCell
        hint.labelColor = Color.Black.contrast(fullcolorCell)
        bx.parent.foreach(_.redraw())

  def main(args: Array[String]): Unit =
    App.setColor(fullcolorCell, 145, 159, 170)
    val window = Window(400, 400, "color_chooser")
    val box = Frame(30, 30, 340, 340)
    box.box = BoxType.ThinDownBox
    c = fullcolorCell
    box.color = c
    hint = Frame(40, 40, 320, 30, "Pick background color with buttons:")
    hint.align = Align.Inside
    val b1 = fltk.Button(120, 80, 180, 30, "fl_show_colormap()")
    b1.setCallback(_ => cb1(box))
    val b2 = fltk.Button(120, 120, 180, 30, "fl_color_chooser()")
    b2.setCallback(_ => cb2(box))
    val imageBox = Frame(160, 190, width, height)
    Using.resource(RgbImage(makeImage(), width, height, ColorDepth.Rgb8))(img => imageBox.image = Some(img))
    Frame(160, 310, 120, 30, "Example of fl_draw_image()")
    val p = pens(60, 180, 3 * 8, 120, "lines")
    p.align = Align.Top
    // (the command-line visual selection - "r", "c", X11 visual ids - is left out)
    window.end()
    window.show()
    App.run()
