// Ported from FLTK `test/pixmap.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/pixmap.cxx
//   Copyright 1998-2023 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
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
object Pixmap extends harness.Example:
  def source = harness.Source.fltk("test/pixmap.cxx")

  var leftb, rightb, topb, bottomb, insideb, overb, inactb: ToggleButton = null
  var b: Button                = null
  var w: DoubleWindow          = null
  var pixmap: AnimGifImage     = null
  var depixmap: AnimGifImage   = null
  var play, stop, step: Button = null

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

  def playCb(): Unit = { pixmap.start(); depixmap.start() }
  def stopCb(): Unit = { pixmap.stop(); depixmap.stop() }
  def stepCb(): Unit = { pixmap.nextFrame(); depixmap.nextFrame() }

  def run(): Unit =
    // Fl::visual(FL_RGB): only matters on X11. A deliberate raw call: there's
    // no typed Fl::visual.
    val _ = fltk.sys.fl.Fl_visual(0) // FL_RGB

    w = DoubleWindow(400, 440, "")
    b = Button(130, 170, 140, 140, "Pixmap")

    // Fl_Anim_GIF_Image::animate = true only affects GIFs loaded as plain
    // Fl_GIF_Image (e.g. through Fl_Shared_Image); cfltk has no setter.
    // Like the original's, it is never freed: it plays until the program ends.
    pixmap = AnimGifImage.load(harness.Assets("fluid.animated.gif"), Some(b), AnimGifFlags.DontResizeCanvas)
    pixmap.speed = 0.5
    // b.image(pixmap): loading with b as the canvas made it b's image

    // The widget gets its own copy of the deimage (cfltk's set_deimage
    // copies); drive that one. b owns it.
    val copy = pixmap.copy()
    copy.inactive()
    b.deimage = Some(copy)
    copy.close()
    depixmap = b.deimage match
      case Some(g: AnimGifImage) => g
      case other                 => throw AssertionError(s"deimage is $other")

    def toggle(x: Int, y: Int, ww: Int, label: String): ToggleButton =
      val t = ToggleButton(x, y, ww, 25, label)
      t.setCallback(_ => buttonCb())
      t
    leftb = toggle(25, 50, 50, "left")
    rightb = toggle(75, 50, 50, "right")
    topb = toggle(125, 50, 50, "top")
    bottomb = toggle(175, 50, 50, "bottom")
    insideb = toggle(225, 50, 50, "inside")
    overb = toggle(25, 75, 100, "text over")
    inactb = toggle(125, 75, 100, "inactive")

    def control(x: Int, label: String)(cb: => Unit): Button =
      val c = Button(x, 50, 25, 25, label)
      c.labelColor = Color.Dark2
      c.setCallback(_ => cb)
      c
    play = control(300, "@>")(playCb())
    stop = control(325, "@||")(stopCb())
    step = control(350, "@|>")(stepCb())

    w.makeResizable(true)
    w.end()
    w.show()
    App.run()

  private def click(t: ToggleButton, on: Boolean): Unit = { t.value = on; t.doCallback() }

  override def selfTest(): Unit =
    // both animations play; the deimage is a separate, greyed copy
    assert(b.image.exists(_.raw == pixmap.raw), "b doesn't show the animation")
    assert(pixmap.playing && depixmap.playing && depixmap.raw != pixmap.raw, s"playing ${pixmap.playing} ${depixmap.playing}")
    assert(pixmap.speed == 0.5 && depixmap.speed == 0.5, s"speed ${pixmap.speed} ${depixmap.speed}")
    assert(b.w == 140, "the canvas was resized (DONT_RESIZE_CANVAS)")

    stop.doCallback()
    assert(!pixmap.playing && !depixmap.playing, "stop")
    // (no frame getter: this shows only that a step doesn't start playing)
    step.doCallback()
    assert(!pixmap.playing, "step started the animation")
    play.doCallback()
    assert(pixmap.playing && depixmap.playing, "play")

    click(leftb, true); click(topb, true)
    assert(b.align == (Align.Left | Align.Top), s"align ${b.align}")
    click(insideb, true); click(overb, true)
    assert(b.align == (Align.Left | Align.Top | Align.Inside | Align.TextOverImage), s"align ${b.align}")
    click(leftb, false); click(topb, false); click(insideb, false); click(overb, false)
    assert(b.align == Align.Center, s"align ${b.align}")
    click(inactb, true)
    assert(!b.active, "inactive")
    App.flush() // draws the deimage
    click(inactb, false)
    assert(b.active, "active")
