// Ported from FLTK `test/image.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/image.cxx
//   Copyright 1998-2021 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/Image.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}
import scala.util.Using

import fltk.effect.*
import harness.{Check, Mvu}
import Support.AlignToggles

/** FLTK test/image.cxx: a button with a generated RGBA image (color
  * gradient, transparent in the middle) and its grayed copy as the
  * inactive image; toggle buttons set the label alignment and deactivate
  * it. The model is what the toggles select; the view puts it on the button.
  */
object Image extends harness.FpExample:
  def name    = "fltktest/image"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/Image.scala")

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

  type Model = (Align, Boolean) // alignment, inactive

  final case class Ui(w: Widget[fltk.DoubleWindow], b: Button, toggles: AlignToggles, mvu: Mvu[Model])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      // (the X11-only visual selection, -v <id>, is left out)
      w <- gui.window { val w = fltk.DoubleWindow(400, 400, "image"); w.color = Color.White; w }
      b <- w.child {
             val b = fltk.Button(140, 160, 120, 120, "Image w/Alpha")
             Using.resource(fltk.RgbImage(makeImage(), width, height, fltk.ColorDepth.Rgba8)) { rgb =>
               Using.resource(rgb.copy()) { dergb =>
                 dergb.inactive()
                 b.image = Some(rgb)
                 b.deimage = Some(dergb)
               }
             }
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

  /** Pixels of the button (drawn offscreen) that are strongly red, as
    * the image's upper-left corner is.
    */
  private def redPixels(b: Button): IO[Int] = b.exec { b =>
    val (px, w, h) = Support.rgb(b)
    (0 until w * h).count(i => (px(3 * i) & 0xff) > 180 && (px(3 * i + 1) & 0xff) < 100 && (px(3 * i + 2) & 0xff) < 100)
  }

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*, toggles.*
    def click(t: Widget[fltk.ToggleButton]) = mvu.after(toggles.click(t))
    def state = b.exec(b => (b.align, b.active))
    for
      imgs <- b.exec(b => (b.image.map(i => (i.w, i.h, i.depth)), b.deimage.map(i => (i.w, i.h))))
      _ <- Check(imgs._1.contains((width, height, 4)), "RGBA image")
      _ <- Check(imgs._2.contains((width, height)), "inactive image")
      // the image is drawn (with its label, inside the button: centered alignment)
      red <- redPixels(b)
      _ <- Check(red > 100, s"only $red red pixels: image not drawn")
      _ <- click(rightb) >> click(bottomb)
      s <- state
      _ <- Check(s._1 == (Align.Right | Align.Bottom), s"align ${s._1.code}")
      // outside alignments move the whole label, image included, out of the button
      r <- redPixels(b)
      _ <- Check(r < red / 10, "image still inside the button with an outside alignment")
      _ <- click(rightb) >> click(bottomb)
      s <- state
      _ <- Check(s._1 == Align.Center, s"align ${s._1.code}")
      // inactive: the grayed copy is drawn instead
      _ <- click(inactb)
      s <- state
      _ <- Check(!s._2)
      grayed <- redPixels(b)
      _ <- Check(grayed < red / 2, s"inactive image not grayed: $grayed red pixels, active $red")
      _ <- click(inactb)
      s <- state
      _ <- Check(s._2, "not re-activated")
      again <- redPixels(b) // (not always identical: about 5% more on later draws, seen on macOS)
      _ <- Check(math.abs(again - red) <= red / 10, s"$again red pixels after re-activating, $red before")
    yield ()
