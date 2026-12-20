// Ported from fltk-rs `fltk/examples/image.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/image.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/ImageExample.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}

import fltk.effect.*
import harness.Check

/** fltk-rs examples/image.rs: a SharedImage as a label image, scaled after
  * it was set. No logic: the program is a resource holding the window.
  */
object ImageExample extends harness.FpExample:
  def name    = "rs/image_example"
  def mirrors = Some("examples/upstream/src/main/scala/rs/ImageExample.scala")

  final case class Ui(win: Window, frame: Frame)

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _     <- Resource.eval(gui.setScheme(Scheme.Gleam))
      built <- PortKit.built(gui) {
                 val wind  = fltk.Window().withSize(400, 300)
                 val frame = fltk.Frame().sizeOfParent()
                 val image = fltk.SharedImage.load(PortKit.asset("calc.jpg"))
                 // Setting an image gives the frame a copy, but a SharedImage's copy is
                 // the same pooled image with its reference count raised: closing
                 // `image` drops only this handle's reference.
                 frame.image = Some(image)
                 image.close()
                 frame.image.get.scale(200, 200, proportional = true, canExpand = true)
                 wind.end()
                 wind.makeResizable(true)
                 (wind, gui.wrap(frame))
               }
      (win, frame) = built
      _     <- Resource.eval(win.show)
    yield Ui(win, frame)

  def awaitDone(ui: Ui): IO[Unit] = ui.win.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    for
      img  <- ui.frame.exec(_.image.map(i => (i.w, i.h, i.dataW, i.dataH)))
      _    <- Check(img.isDefined, "no image")
      Some((w, h, dw, dh)) = img: @unchecked
      // 501x657 scaled proportionally into 200x200
      _    <- Check(h == 200 && (w - 152).abs <= 1, s"image is ${w}x$h")
      _    <- Check(dw == 501 && dh == 657, s"data is ${dw}x$dh (the copy was resampled)")
      // the cache gives every load of the file the pooled image the frame shows
      same <- ui.frame.exec { f =>
                val a = fltk.SharedImage.load(PortKit.asset("calc.jpg"))
                val b = fltk.SharedImage.load(PortKit.asset("calc.jpg"))
                try f.image.exists(i => a.raw == b.raw && a.raw == i.raw) finally { a.close(); b.close() }
              }
      _    <- Check(same, "not one pooled image")
    yield ()
