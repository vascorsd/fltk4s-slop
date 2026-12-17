// Ported from FLTK `examples/animgifimage-simple.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/animgifimage-simple.cxx
//   No notice in the file itself; FLTK is Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltkexamples/AnimgifimageSimple.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltkexamples

import cats.effect.{IO, Resource}
import scala.scalanative.unsafe.Ptr

import fltk.effect.*
import fltk.{AnimGifFlags, AnimGifImage}
import fltk.sys.{image as si, Fl_Anim_GIF_Image}

/** FLTK examples/animgifimage-simple.cxx: an animated GIF playing in a box,
  * scaled to the box (which it doesn't resize), behind the box's label.
  * FLTK plays the animation by itself: there is no program logic beyond
  * loading it (and ending at once if it isn't valid, as the original does).
  *
  * The GIF is FLTK's test/images/fltk_animated.gif. As in the core version,
  * `ld()` is a raw cfltk call, frames are counted by their delays and the
  * image's data size is the GIF canvas.
  */
object AnimgifimageSimple extends harness.FpExample:
  def name    = "fltkexamples/animgifimage_simple"
  def mirrors = Some("examples/upstream/src/main/scala/fltkexamples/AnimgifimageSimple.scala")

  final case class Ui(win: Widget[fltk.DoubleWindow], canvas: Frame, animgif: AnimGifImage, valid: Boolean)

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
                   val a = AnimGifImage.load(defaultImage, Some(c), AnimGifFlags.DontResizeCanvas)
                   a.scale(c.w, c.h, proportional = true, canExpand = true)
                   a
                 })(a => gui.exec(a.close()))
      valid   <- Resource.eval(gui.exec {
                   val valid  = !animgif.failed
                   val frames = Iterator.from(0).takeWhile(animgif.delay(_) > 0).size
                   println(s"$defaultImage: ld=${si.Fl_Anim_GIF_Image_ld(animgif.raw.asInstanceOf[Ptr[Fl_Anim_GIF_Image]])}, valid=${if valid then 1 else 0}, frames=$frames, size=${animgif.dataW}x${animgif.dataH}")
                   valid
                 })
    yield Ui(win, canvas, animgif, valid)

  def awaitDone(ui: Ui): IO[Unit] = if ui.valid then ui.win.closeRequested else IO.unit

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    gui.exec {
      val c = canvas.core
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
