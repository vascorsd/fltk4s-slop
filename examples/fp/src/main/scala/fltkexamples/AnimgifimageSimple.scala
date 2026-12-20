// Ported from FLTK `examples/animgifimage-simple.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/animgifimage-simple.cxx
//   No notice in the file itself; FLTK is Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltkexamples/AnimgifimageSimple.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltkexamples

import cats.effect.{IO, Resource}
import cats.syntax.all.*

import fltk.effect.*
import fltk.{AnimGifFlags, AnimGifImage, ImageLoadException}

/** FLTK examples/animgifimage-simple.cxx: an animated GIF playing in a box,
  * scaled to the box (which it doesn't resize), behind the box's label.
  * FLTK plays the animation by itself: there is no program logic beyond
  * loading it (and ending at once if it isn't valid, as the original does).
  *
  * The GIF is FLTK's test/images/fltk_animated.gif. As in the core version,
  * frames are counted by their delays, the image's data size is the GIF
  * canvas, and a GIF that isn't valid is one `load` throws for.
  */
object AnimgifimageSimple extends harness.FpExample:
  def name    = "fltkexamples/animgifimage_simple"
  def mirrors = Some("examples/upstream/src/main/scala/fltkexamples/AnimgifimageSimple.scala")

  /** `animgif`: None if it isn't valid. */
  final case class Ui(win: Widget[fltk.DoubleWindow], canvas: Frame, animgif: Option[AnimGifImage])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      win     <- gui.window(fltk.DoubleWindow(400, 300, "Fl_Anim_GIF_Image demo"))
      // prepare a canvas (widget) for the animation
      canvas  <- win.child {
                   val c = fltk.Frame(20, 40, 400 - 40, 300 - 80, "Hello from FLTK GIF-animation!")
                   c.align = Align.Top | Align.ImageBackdrop
                   c.labelSize = 20
                   c
                 }
      _       <- Resource.eval(win.exec(w => w.resizable(w)) >> win.show)
      // Load the animated gif as image of the `canvas` widget and start it
      // immediately, *not* changing the canvas size (DONT_RESIZE_CANVAS); then
      // scale it to the canvas. Freed (stopped) before the canvas is deleted.
      defaultImage = harness.Assets("fltk_animated.gif")
      animgif <- Resource.make(canvas.exec { c =>
                   try
                     val a = AnimGifImage.load(defaultImage, Some(c), AnimGifFlags.DontResizeCanvas)
                     a.scale(c.w, c.h, proportional = true, canExpand = true)
                     Some(a)
                   catch case _: ImageLoadException => None
                 })(_.traverse_(a => gui.exec(a.close())))
      // check if loading succeeded
      _       <- Resource.eval(gui.exec {
                   animgif match
                     case None => println(s"$defaultImage: valid=0") // like the original, end without running
                     case Some(a) =>
                       val frames = Iterator.from(0).takeWhile(a.delay(_) > 0).size
                       println(s"$defaultImage: ld=${a.lineData}, valid=1, frames=$frames, size=${a.dataW}x${a.dataH}")
                 })
    yield Ui(win, canvas, animgif)

  def awaitDone(ui: Ui): IO[Unit] = if ui.animgif.isDefined then ui.win.closeRequested else IO.unit

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    gui.exec {
      val c = canvas.core
      val animgif = ui.animgif.getOrElse(throw AssertionError("the GIF didn't load"))
      assert(animgif.isAnimated && animgif.playing, s"animated ${animgif.isAnimated}, playing ${animgif.playing}")
      assert(c.image.exists(_.raw == animgif.raw), "the canvas doesn't show the animation")
      // DONT_RESIZE_CANVAS: the box keeps its size; the animation is scaled to fit it
      assert(c.w == 360 && c.h == 220, s"canvas resized to ${c.w}x${c.h}")
      val (iw, ih) = (animgif.w, animgif.h)
      assert(iw <= 360 && ih <= 220 && (iw == 360 || ih == 220), s"animation is ${iw}x$ih, not fitted to 360x220")
      // proportional: same aspect ratio as the GIF
      val (dw, dh) = (animgif.dataW, animgif.dataH)
      assert(math.abs(iw.toDouble / ih - dw.toDouble / dh) < 0.05, s"${iw}x$ih vs ${dw}x$dh")
      assert(Iterator.from(0).takeWhile(animgif.delay(_) > 0).size > 1, "fewer than two frames")
    }
