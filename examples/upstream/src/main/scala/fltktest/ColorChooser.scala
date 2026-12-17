// Ported from FLTK `test/color_chooser.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/color_chooser.cxx
//   Copyright 1998-2018 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import scala.util.Using

import fltk.*

/** FLTK test/color_chooser.cxx: pick the background color with
  * `fl_show_colormap()` (the 256-color palette) or `fl_color_chooser()` (an
  * RGB/HSV dialog); also shows an RGB gradient image and the gray ramp.
  */
object ColorChooser extends harness.Example:
  def source = harness.Source.fltk("test/color_chooser.cxx")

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
  private var hint: Frame     = null
  private var box: Frame      = null
  private var imageBox: Frame = null
  private var p: Frame        = null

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

  def run(): Unit =
    App.setColor(fullcolorCell, 145, 159, 170)
    val window = Window(400, 400, "color_chooser")
    box = Frame(30, 30, 340, 340)
    box.box = BoxType.ThinDownBox
    c = fullcolorCell
    box.color = c
    hint = Frame(40, 40, 320, 30, "Pick background color with buttons:")
    hint.align = Align.Inside
    val b1 = fltk.Button(120, 80, 180, 30, "fl_show_colormap()")
    b1.setCallback(_ => cb1(box))
    val b2 = fltk.Button(120, 120, 180, 30, "fl_color_chooser()")
    b2.setCallback(_ => cb2(box))
    imageBox = Frame(160, 190, width, height)
    Using.resource(RgbImage(makeImage(), width, height, ColorDepth.Rgb8))(img => imageBox.image = Some(img))
    Frame(160, 310, 120, 30, "Example of fl_draw_image()")
    p = pens(60, 180, 3 * 8, 120, "lines")
    p.align = Align.Top
    // (the command-line visual selection - "r", "c", X11 visual ids - is left out)
    window.end()
    window.show()
    App.run()

  /** Pixel (x, y) of widget `w` drawn offscreen. */
  private def pixel(w: Widget, x: Int, y: Int): (Int, Int, Int) =
    Using.resource(ImageSurface(w.w, w.h)) { surf =>
      surf.draw(w)
      Using.resource(surf.image()) { img =>
        val px = img.toRgbData
        val i  = (y * img.w + x) * 3
        (px(i) & 0xff, px(i + 1) & 0xff, px(i + 2) & 0xff)
      }
    }

  override def selfTest(): Unit =
    assert(fullcolorCell.toRgb == (145, 159, 170) && box.color == fullcolorCell)
    assert(imageBox.image.exists(i => i.w == width && i.h == height && i.depth == 3))
    // the gray ramp: darkest on the left, lightest on the right
    val (l, _, _) = pixel(p, 0, 60)
    val (r, _, _) = pixel(p, 23, 60)
    assert(l < 30 && r > 220, s"gray ramp from $l to $r")
    // fl_color_chooser(): a timer sets the dialog's color and presses OK
    // (fl_show_colormap() isn't tested: only a click or a key ends it)
    var title = ""
    App.addTimeout(0.0) { _ =>
      App.modal.foreach { w =>
        title = w.label
        w.child(0).collect { case cc: fltk.ColorChooser => cc.setRgb(10, 20, 30) }
        w.child(2).foreach(_.doCallback()) // OK
      }
    }
    cb2(box) // runs the dialog's loop until OK
    assert(title == "New color:", s"dialog title '$title'")
    assert(c == fullcolorCell && box.color == fullcolorCell && fullcolorCell.toRgb == (10, 20, 30),
      s"color is ${fullcolorCell.toRgb}")
    assert(hint.labelColor == Color.Black.contrast(fullcolorCell))
    assert(hint.labelColor != Color.Black, "dark background: the hint should switch to a light color")
