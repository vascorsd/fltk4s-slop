// Ported from FLTK `test/pixmap.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/pixmap.cxx
//   Copyright 1998-2023 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/pixmap.cxx: a button showing the animated FLUID icon (and a
  * greyed copy of it when deactivated), toggle buttons that set the label's
  * alignment relative to the image, and play / stop / step buttons for the
  * animation. The original embeds the GIF in a header; it is loaded from
  * the same file here.
  */
object Pixmap:
  def main(args: Array[String]): Unit =
    // Fl::visual(FL_RGB): only matters on X11. A deliberate raw call: there's
    // no typed Fl::visual.
    val _ = fltk.sys.fl.Fl_visual(0) // FL_RGB

    val w = DoubleWindow(400, 440, "")
    val b = Button(130, 170, 140, 140, "Pixmap")

    // Fl_Anim_GIF_Image::animate = true only affects GIFs loaded as plain
    // Fl_GIF_Image (e.g. through Fl_Shared_Image); cfltk has no setter.
    // Like the original's, it is never freed: it plays until the program ends.
    val pixmap = AnimGifImage.load("assets/fluid.animated.gif", Some(b), AnimGifFlags.DontResizeCanvas)
    pixmap.speed = 0.5
    // b.image(pixmap): loading with b as the canvas made it b's image

    // The widget gets its own copy of the deimage (cfltk's set_deimage
    // copies); drive that one. b owns it.
    val copy = pixmap.copy()
    copy.inactive()
    b.deimage = Some(copy)
    copy.close()
    val depixmap = b.deimage match
      case Some(g: AnimGifImage) => g
      case other                 => throw AssertionError(s"deimage is $other")

    def toggle(x: Int, y: Int, ww: Int, label: String) = ToggleButton(x, y, ww, 25, label)
    val leftb   = toggle(25, 50, 50, "left")
    val rightb  = toggle(75, 50, 50, "right")
    val topb    = toggle(125, 50, 50, "top")
    val bottomb = toggle(175, 50, 50, "bottom")
    val insideb = toggle(225, 50, 50, "inside")
    val overb   = toggle(25, 75, 100, "text over")
    val inactb  = toggle(125, 75, 100, "inactive")
    def buttonCb(): Unit =
      var i = Align.Center
      if leftb.value then i = i | Align.Left
      if rightb.value then i = i | Align.Right
      if topb.value then i = i | Align.Top
      if bottomb.value then i = i | Align.Bottom
      if insideb.value then i = i | Align.Inside
      if overb.value then i = i | Align.TextOverImage
      b.align = i
      if inactb.value then b.deactivate()
      else b.activate()
      w.redraw()
    for t <- Seq(leftb, rightb, topb, bottomb, insideb, overb, inactb) do t.setCallback(_ => buttonCb())

    def control(x: Int, label: String)(cb: => Unit): Unit =
      val c = Button(x, 50, 25, 25, label)
      c.labelColor = Color.Dark2
      c.setCallback(_ => cb)
    control(300, "@>") { pixmap.start(); depixmap.start() }   // play
    control(325, "@||") { pixmap.stop(); depixmap.stop() }    // stop
    control(350, "@|>") { pixmap.nextFrame(); depixmap.nextFrame() } // step

    w.makeResizable(true)
    w.end()
    w.show()
    App.run()
