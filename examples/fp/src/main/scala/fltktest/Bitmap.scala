// Ported from FLTK `test/bitmap.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/bitmap.cxx
//   Copyright 1998-2021 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/Bitmap.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}
import scala.util.Using

import fltk.effect.*
import harness.{Check, Mvu}
import Support.AlignToggles

/** FLTK test/bitmap.cxx: a button with a bitmap (the sorceress XBM) and
  * toggle buttons that set the label alignment (left, right, top, bottom,
  * inside, text over image) and deactivate it. The model is what the
  * toggles select; the view puts it on the button.
  */
object Bitmap extends harness.FpExample:
  def name    = "fltktest/bitmap"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/Bitmap.scala")

  type Model = (Align, Boolean) // alignment, inactive

  final case class Ui(w: Widget[fltk.DoubleWindow], b: Button, toggles: AlignToggles, mvu: Mvu[Model])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      w <- gui.window(fltk.DoubleWindow(400, 400, "bitmap"))
      b <- w.child {
             val b = fltk.Button(140, 160, 120, 120, "Bitmap")
             // FLTK compiles pixmaps/sorceress.xbm in as an Fl_Bitmap; cfltk has no
             // Fl_Bitmap constructor, so the same file is loaded as Fl_XBM_Image (an Fl_Bitmap)
             Using.resource(fltk.XbmImage.load(Support.Assets("sorceress.xbm")))(img => b.image = Some(img))
             b
           }
      toggles <- AlignToggles(w)
      _       <- Resource.eval(w.exec(x => x.resizable(x)) >> w.show)
      picks   <- toggles.selections
      mvu     <- Mvu[Model, Model]((Align.Center, false), picks)((_, m) => m) { (_, m) =>
                   gui.exec {
                     b.core.align = m._1
                     if m._2 then b.core.deactivate() else b.core.activate()
                     w.core.redraw()
                   }
                 }
    yield Ui(w, b, toggles, mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.w.closeRequested, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*, toggles.*
    def click(t: Widget[fltk.ToggleButton]) = mvu.after(toggles.click(t))
    def state = b.exec(b => (b.align, b.active))
    for
      img <- b.exec(_.image.map(i => (i.w, i.h)))
      _ <- Check(img.contains((75, 75)), s"bitmap is $img")
      _ <- click(leftb) >> click(topb)
      s <- state
      _ <- Check(s._1 == (Align.Left | Align.Top), s"align ${s._1.name}")
      _ <- click(insideb) >> click(overb)
      s <- state
      _ <- Check(s._1 == (Align.Left | Align.Top | Align.Inside | Align.TextOverImage), s"align ${s._1.code}")
      _ <- click(leftb) >> click(topb) >> click(insideb) >> click(overb)
      s <- state
      _ <- Check(s._1 == Align.Center)
      _ <- click(inactb)
      s <- state
      _ <- Check(!s._2, "inactive toggle didn't deactivate the button")
      _ <- click(inactb)
      s <- state
      _ <- Check(s._2)
    yield ()
