// Ported from FLTK `test/pixmap.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/pixmap.cxx
//   Copyright 1998-2023 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/Pixmap.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}
import fs2.concurrent.SignallingRef

import fltk.effect.*
import harness.{Check, Logic, Mvu}
import Support.AlignToggles

/** FLTK test/pixmap.cxx: a button showing the animated FLUID icon (and a
  * greyed copy of it when deactivated), toggle buttons that set the label's
  * alignment relative to the image, and play / stop / step buttons for the
  * animation. The original embeds the GIF in a header; it is loaded from
  * the same file here. The toggles are a model / view; the animation
  * controls a stream of commands.
  */
object Pixmap extends harness.FpExample:
  def name    = "fltktest/pixmap"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/Pixmap.scala")

  type Model = (Align, Boolean) // alignment, inactive

  enum Cmd:
    case Play, Stop, Step

  final case class Ui(
      w: Widget[fltk.DoubleWindow],
      b: Button,
      pixmap: fltk.AnimGifImage,
      depixmap: fltk.AnimGifImage,
      toggles: AlignToggles,
      play: Button,
      stop: Button,
      step: Button,
      mvu: Mvu[Model],
      handled: SignallingRef[IO, Int], // commands handled (for the test)
      logic: IO[Nothing]
  )

  private def control(x: Int, label: String) =
    val c = fltk.Button(x, 50, 25, 25, label)
    c.labelColor = Color.Dark2
    c

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      // Fl::visual(FL_RGB): only matters on X11. A deliberate raw call: there's
      // no typed Fl::visual.
      _ <- Resource.eval(gui.exec(fltk.sys.fl.Fl_visual(0)).void)
      w <- gui.window(fltk.DoubleWindow(400, 440, ""))
      b <- w.child(fltk.Button(130, 170, 140, 140, "Pixmap"))
      // Fl_Anim_GIF_Image::animate = true only affects GIFs loaded as plain
      // Fl_GIF_Image (e.g. through Fl_Shared_Image); cfltk has no setter.
      // Closed on release (it stops, and leaves b if b is still there).
      pixmap <- gui.owned {
                  val pixmap = fltk.AnimGifImage.load(Support.Assets("fluid.animated.gif"), Some(b.core), fltk.AnimGifFlags.DontResizeCanvas)
                  pixmap.speed = 0.5
                  // b.image(pixmap): loading with b as the canvas made it b's image
                  pixmap
                }
      depixmap <- Resource.eval(gui.exec {
                  // The widget gets its own copy of the deimage (cfltk's set_deimage
                  // copies); drive that one. b owns it.
                  val copy = pixmap.copy()
                  copy.inactive()
                  b.core.deimage = Some(copy)
                  copy.close()
                  b.core.deimage match
                    case Some(g: fltk.AnimGifImage) => g
                    case other                      => throw AssertionError(s"deimage is $other")
                })
      toggles <- AlignToggles(w)
      play    <- w.child(control(300, "@>"))
      stop    <- w.child(control(325, "@||"))
      step    <- w.child(control(350, "@|>"))
      _       <- Resource.eval(w.exec(_.makeResizable(true)) >> w.show)
      picks   <- toggles.selections
      mvu     <- Mvu[Model, Model]((Align.Center, false), picks)((_, m) => m) { (_, m) =>
                   gui.exec {
                     b.core.align = m._1
                     if m._2 then b.core.deactivate() else b.core.activate()
                     w.core.redraw()
                   }
                 }
      plays   <- play.subscribeCallbacks(_ => Cmd.Play)
      stops   <- stop.subscribeCallbacks(_ => Cmd.Stop)
      steps   <- step.subscribeCallbacks(_ => Cmd.Step)
      handled <- Resource.eval(SignallingRef[IO].of(0))
      logic   <- Logic(plays.merge(stops).merge(steps).foreach { cmd =>
                   gui.exec(Seq(pixmap, depixmap).foreach { p =>
                     cmd match
                       case Cmd.Play => p.start()
                       case Cmd.Stop => p.stop()
                       case Cmd.Step => p.nextFrame()
                   }) >> handled.update(_ + 1)
                 }.compile.drain)
    yield Ui(w, b, pixmap, depixmap, toggles, play, stop, step, mvu, handled, logic)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.w.closeRequested, IO.race(ui.mvu.failed, ui.logic)).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*, toggles.*
    def set(t: Widget[fltk.ToggleButton], on: Boolean) = mvu.after(toggles.set(t, on))
    def playing = gui.exec((pixmap.playing, depixmap.playing))
    def state   = b.exec(b => (b.align, b.active))
    def after(click: IO[Unit]) = handled.get.flatMap(n => click >> handled.waitUntil(_ > n))
    for
      // both animations play; the deimage is a separate, greyed copy
      s <- gui.exec((b.core.image.exists(_.raw == pixmap.raw), depixmap.raw != pixmap.raw, pixmap.speed, depixmap.speed, b.core.w))
      _ <- Check(s._1, "b doesn't show the animation")
      p <- playing
      _ <- Check(p == (true, true) && s._2, s"playing $p")
      _ <- Check(s._3 == 0.5 && s._4 == 0.5, s"speed ${s._3} ${s._4}")
      _ <- Check(s._5 == 140, "the canvas was resized (DONT_RESIZE_CANVAS)")

      // each command waits until it has been handled
      _ <- after(stop.click)
      p <- playing
      _ <- Check(p == (false, false), "stop")
      // (no frame getter: this shows only that a step doesn't start playing)
      _ <- after(step.click)
      p <- playing
      _ <- Check(!p._1, "step started the animation")
      _ <- after(play.click)
      p <- playing
      _ <- Check(p == (true, true), "play")

      _ <- set(leftb, true) >> set(topb, true)
      a <- state
      _ <- Check(a._1 == (Align.Left | Align.Top), s"align ${a._1}")
      _ <- set(insideb, true) >> set(overb, true)
      a <- state
      _ <- Check(a._1 == (Align.Left | Align.Top | Align.Inside | Align.TextOverImage), s"align ${a._1}")
      _ <- set(leftb, false) >> set(topb, false) >> set(insideb, false) >> set(overb, false)
      a <- state
      _ <- Check(a._1 == Align.Center, s"align ${a._1}")
      _ <- set(inactb, true)
      a <- state
      _ <- Check(!a._2, "inactive")
      _ <- gui.exec(fltk.App.flush()) // draws the deimage
      _ <- set(inactb, false)
      a <- state
      _ <- Check(a._2, "active")
    yield ()
