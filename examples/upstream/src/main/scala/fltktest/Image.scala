// Ported from FLTK `test/image.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/image.cxx
//   Copyright 1998-2021 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import scala.util.Using

import fltk.*

/** FLTK test/image.cxx: a button with a generated RGBA image (color
  * gradient, transparent in the middle) and its grayed copy as the
  * inactive image; toggle buttons set the label alignment and deactivate it.
  */
object Image extends harness.Example:
  def source = harness.Source.fltk("test/image.cxx")

  val width  = 100
  val height = 100

  def makeImage(): Array[Byte] =
    val image = new Array[Byte](4 * width * height)
    var p = 0
    def put(v: Int): Unit = { image(p) = v.toByte; p += 1 }
    for y <- 0 until height do
      var yy = y.toDouble / (height - 1)
      for x <- 0 until width do
        var xx = x.toDouble / (width - 1)
        put((255 * ((1 - xx) * (1 - yy))).toInt) // red in upper-left
        put((255 * ((1 - xx) * yy)).toInt)       // green in lower-left
        put((255 * (xx * yy)).toInt)             // blue in lower-right
        xx -= 0.5
        yy -= 0.5
        val alpha = (255 * math.sqrt(xx * xx + yy * yy)).toInt
        if alpha < 255 then put(alpha) // alpha transparency
        else put(255)
        yy += 0.5
    image

  private var leftb, rightb, topb, bottomb, insideb, overb, inactb: ToggleButton = null
  private var b: Button       = null
  private var w: DoubleWindow = null

  def buttonCb(): Unit =
    var i = Align.Center
    if leftb.value then i = i | Align.Left
    if rightb.value then i = i | Align.Right
    if topb.value then i = i | Align.Top
    if bottomb.value then i = i | Align.Bottom
    if insideb.value then i = i | Align.Inside
    if overb.value then i = i | Align.TextOverImage
    b.align = i
    if inactb.value then b.deactivate() else b.activate()
    w.redraw()

  def run(): Unit =
    // (the X11-only visual selection, -v <id>, is left out)
    w = DoubleWindow(400, 400, "image")
    w.color = Color.White
    b = Button(140, 160, 120, 120, "Image w/Alpha")
    Using.resource(RgbImage(makeImage(), width, height, ColorDepth.Rgba8)) { rgb =>
      Using.resource(rgb.copy()) { dergb =>
        dergb.inactive()
        b.image = Some(rgb)
        b.deimage = Some(dergb)
      }
    }
    def toggle(x: Int, y: Int, ww: Int, l: String) =
      val t = ToggleButton(x, y, ww, 25, l)
      t.setCallback(_ => buttonCb())
      t
    leftb = toggle(25, 50, 50, "left")
    rightb = toggle(75, 50, 50, "right")
    topb = toggle(125, 50, 50, "top")
    bottomb = toggle(175, 50, 50, "bottom")
    insideb = toggle(225, 50, 50, "inside")
    overb = toggle(25, 75, 100, "text over")
    inactb = toggle(125, 75, 100, "inactive")
    w.resizable(w)
    w.end()
    w.show()
    App.run()

  private def click(t: ToggleButton): Unit = { t.value = !t.value; t.doCallback() }

  /** Pixels of the button (drawn offscreen) that are strongly red, as
    * the image's upper-left corner is.
    */
  private def redPixels(): Int =
    Using.resource(ImageSurface(b.w, b.h)) { surf =>
      surf.draw(b)
      Using.resource(surf.image()) { img =>
        val px = img.toRgbData
        (0 until img.w * img.h).count(i => (px(3 * i) & 0xff) > 180 && (px(3 * i + 1) & 0xff) < 100 && (px(3 * i + 2) & 0xff) < 100)
      }
    }

  override def selfTest(): Unit =
    assert(b.image.exists(i => i.w == width && i.h == height && i.depth == 4), "RGBA image")
    assert(b.deimage.exists(i => i.w == width && i.h == height), "inactive image")
    // the image is drawn (with its label, inside the button: centered alignment)
    val red = redPixels()
    assert(red > 100, s"only $red red pixels: image not drawn")
    click(rightb); click(bottomb)
    assert(b.align == (Align.Right | Align.Bottom), s"align ${b.align.code}")
    // outside alignments move the whole label, image included, out of the button
    assert(redPixels() < red / 10, "image still inside the button with an outside alignment")
    click(rightb); click(bottomb)
    assert(b.align == Align.Center, s"align ${b.align.code}")
    // inactive: the grayed copy is drawn instead
    click(inactb)
    assert(!b.active)
    val grayed = redPixels()
    assert(grayed < red / 2, s"inactive image not grayed: $grayed red pixels, active $red")
    click(inactb)
    assert(b.active, "not re-activated")
    val again = redPixels() // (not always identical: about 5% more on later draws, seen on macOS)
    assert(math.abs(again - red) <= red / 10, s"$again red pixels after re-activating, $red before")
