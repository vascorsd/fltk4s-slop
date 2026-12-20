// Ported from FLTK `examples/animgifimage-simple.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/animgifimage-simple.cxx
//   No notice in the file itself; FLTK is Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkexamples

import fltk.*

/** FLTK examples/animgifimage-simple.cxx: an animated GIF playing in a box,
  * scaled to the box (which it doesn't resize), behind the box's label.
  *
  * The GIF is FLTK's test/images/fltk_animated.gif (the C++ default; the
  * C++ also takes a file name as argument, this port doesn't). cfltk has
  * no `frames()`, `valid()` or `canvas_w/h()`: the printout counts frames by
  * their delays and uses the image's data size, which is the GIF canvas.
  * Core's `load` throws when the GIF isn't valid, so that is the invalid case.
  */
object AnimgifimageSimple:
  def main(args: Array[String]): Unit =
    val win = DoubleWindow(400, 300, "Fl_Anim_GIF_Image demo")

    // prepare a canvas (widget) for the animation
    val canvas = Frame(20, 40, win.w - 40, win.h - 80, "Hello from FLTK GIF-animation!")
    canvas.align = Align.Top | Align.ImageBackdrop
    canvas.labelSize = 20

    win.resizable(win)
    win.end()
    win.show()

    // Create and load the animated gif as image
    // of the `canvas` widget and start it immediately.
    // We use the `DONT_RESIZE_CANVAS` flag here to tell the
    // animation *not* to change the canvas size (which is the default).
    val defaultImage = "assets/fltk_animated.gif"
    val loaded =
      try Some(AnimGifImage.load(defaultImage, Some(canvas), AnimGifFlags.DontResizeCanvas))
      catch case _: ImageLoadException => None

    // check if loading succeeded
    loaded match
      case None => println(s"$defaultImage: valid=0") // like the original, end without running
      case Some(animgif) =>
        // resize animation to canvas size
        animgif.scale(canvas.w, canvas.h, proportional = true, canExpand = true)
        val frames = Iterator.from(0).takeWhile(animgif.delay(_) > 0).size
        println(s"$defaultImage: ld=${animgif.lineData}, valid=1, frames=$frames, size=${animgif.dataW}x${animgif.dataH}")
        App.run()
