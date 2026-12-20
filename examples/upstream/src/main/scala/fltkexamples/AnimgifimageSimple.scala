// Ported from FLTK `examples/animgifimage-simple.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/animgifimage-simple.cxx
//   No notice in the file itself; FLTK is Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkexamples

import fltk.*

/** FLTK examples/animgifimage-simple.cxx: an animated GIF playing in a box,
  * scaled to the box (which it doesn't resize), behind the box's label.
  *
  * The GIF is FLTK's test/images/fltk_animated.gif (the C++ default; it
  * also takes a file name as argument, the harness passes none). cfltk has
  * no `frames()`, `valid()` or `canvas_w/h()`: the printout counts frames by
  * their delays and uses the image's data size, which is the GIF canvas.
  * Core's `load` throws when the GIF isn't valid, so that is the invalid case.
  */
object AnimgifimageSimple extends harness.Example:
  def source = harness.Source.fltk("examples/animgifimage-simple.cxx")

  private var canvas: Frame          = null
  private var animgif: AnimGifImage = null

  def run(): Unit =
    val win = DoubleWindow(400, 300, "Fl_Anim_GIF_Image demo")

    // prepare a canvas (widget) for the animation
    canvas = Frame(20, 40, win.w - 40, win.h - 80, "Hello from FLTK GIF-animation!")
    canvas.align = Align.Top | Align.ImageBackdrop
    canvas.labelSize = 20

    win.resizable(win)
    win.end()
    win.show()

    // Create and load the animated gif as image
    // of the `canvas` widget and start it immediately.
    // We use the `DONT_RESIZE_CANVAS` flag here to tell the
    // animation *not* to change the canvas size (which is the default).
    val defaultImage = harness.Assets("fltk_animated.gif")
    val loaded =
      try Some(AnimGifImage.load(defaultImage, Some(canvas), AnimGifFlags.DontResizeCanvas))
      catch case _: ImageLoadException => None

    // check if loading succeeded
    loaded match
      case None => println(s"$defaultImage: valid=0") // like the original, end without running
      case Some(a) =>
        animgif = a
        // resize animation to canvas size
        animgif.scale(canvas.w, canvas.h, proportional = true, canExpand = true)
        val frames = Iterator.from(0).takeWhile(animgif.delay(_) > 0).size
        println(s"$defaultImage: ld=${animgif.lineData}, valid=1, frames=$frames, size=${animgif.dataW}x${animgif.dataH}")
        App.run()

  override def selfTest(): Unit =
    assert(animgif.isAnimated && animgif.playing, s"animated ${animgif.isAnimated}, playing ${animgif.playing}")
    assert(canvas.image.exists(_.raw == animgif.raw), "the canvas doesn't show the animation")
    // DONT_RESIZE_CANVAS: the box keeps its size; the animation is scaled to fit it
    assert(canvas.w == 360 && canvas.h == 220, s"canvas resized to ${canvas.w}x${canvas.h}")
    val (iw, ih) = (animgif.w, animgif.h)
    assert(iw <= 360 && ih <= 220 && (iw == 360 || ih == 220), s"animation is ${iw}x$ih, not fitted to 360x220")
    // proportional: same aspect ratio as the GIF
    val (dw, dh) = (animgif.dataW, animgif.dataH)
    assert(math.abs(iw.toDouble / ih - dw.toDouble / dh) < 0.05, s"${iw}x$ih vs ${dw}x$dh")
    assert(Iterator.from(0).takeWhile(animgif.delay(_) > 0).size > 1, "fewer than two frames")
