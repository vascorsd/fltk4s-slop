// Ported from FLTK `test/color_chooser.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/color_chooser.cxx
//   Copyright 1998-2018 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/ColorChooser.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Ref, Resource}
import scala.concurrent.duration.*
import scala.util.Using

import fltk.effect.*
import fltk.{App, Dialog}
import harness.Check
import Support.Machine

/** FLTK test/color_chooser.cxx: pick the background color with
  * `fl_show_colormap()` (the 256-color palette) or `fl_color_chooser()` (an
  * RGB/HSV dialog); also shows an RGB gradient image and the gray ramp.
  * The two buttons are a stream of requests; each runs its dialog with
  * `gui.modal` and gives the new background color (the state).
  */
object ColorChooser extends harness.FpExample:
  def name    = "fltktest/color_chooser"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/ColorChooser.scala")

  val width  = 100
  val height = 100

  def makeImage(): Array[Byte] =
    val image = new Array[Byte](3 * width * height)
    var p = 0
    for y <- 0 until height do
      val yy = y.toDouble / (height - 1)
      for x <- 0 until width do
        val xx = x.toDouble / (width - 1)
        image(p) = (255 * ((1 - xx) * (1 - yy))).toInt.toByte; p += 1 // red in upper-left
        image(p) = (255 * ((1 - xx) * yy)).toInt.toByte; p += 1       // green in lower-left
        image(p) = (255 * (xx * yy)).toInt.toByte; p += 1             // blue in lower-right
    image

  /** class Pens: a box drawn with every color in the gray ramp. */
  private def pens(x: Int, y: Int, w: Int, h: Int, l: String): fltk.Frame =
    val p = fltk.Frame(x, y, w, h, l)
    p.draw({ p =>
      // use every color in the gray ramp:
      for i <- 0 until 3 * 8 do
        fltk.Draw.setDrawColor(Color(Color.Gray0.code + i)) // FL_GRAY_RAMP + i
        fltk.Draw.line(p.x + i, p.y, p.x + i, p.y + p.h)
    }, superDraw = false)
    p

  private val fullcolorCell = Color(16) // FL_FREE_COLOR

  enum Pick:
    case Colormap, Chooser

  final case class Ui(window: Window, box: Frame, hint: Frame, b1: Button, b2: Button, imageBox: Frame, p: Frame, color: Machine[Color])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _      <- Resource.eval(gui.exec(App.setColor(fullcolorCell, 145, 159, 170)))
      window <- gui.window(400, 400, "color_chooser")
      box    <- window.child { val b = fltk.Frame(30, 30, 340, 340); b.box = BoxType.ThinDownBox; b.color = fullcolorCell; b }
      hint   <- window.child { val h = fltk.Frame(40, 40, 320, 30, "Pick background color with buttons:"); h.align = Align.Inside; h }
      b1     <- window.button(120, 80, 180, 30, "fl_show_colormap()")
      b2     <- window.button(120, 120, 180, 30, "fl_color_chooser()")
      imageBox <- window.child {
                    val f = fltk.Frame(160, 190, width, height)
                    Using.resource(fltk.RgbImage(makeImage(), width, height, fltk.ColorDepth.Rgb8))(img => f.image = Some(img))
                    f
                  }
      _      <- window.frame(160, 310, 120, 30, "Example of fl_draw_image()")
      p      <- window.child { val p = pens(60, 180, 3 * 8, 120, "lines"); p.align = Align.Top; p }
      // (the command-line visual selection - "r", "c", X11 visual ids - is left out)
      _      <- Resource.eval(window.show)
      picks1 <- b1.subscribeCallbacks(_ => Pick.Colormap)
      picks2 <- b2.subscribeCallbacks(_ => Pick.Chooser)
      // the background color; the dialogs run in the loop, one at a time
      color  <- Machine(fullcolorCell, picks1.merge(picks2)) { (c, pick) =>
                  def show(next: Color) = gui.exec {
                    box.core.color = next
                    hint.core.labelColor = Color.Black.contrast(next) // fl_contrast(FL_BLACK, c)
                    box.core.parent.foreach(_.redraw())
                  }.as(next)
                  pick match
                    case Pick.Colormap => gui.modal(Dialog.showColormap(c)).flatMap(show)
                    case Pick.Chooser =>
                      gui.modal(Dialog.colorChooser("New color:", fltk.ColorMode.Hsv, c.toRgb)).flatMap {
                        case None => IO.pure(c)
                        case Some((r, g, b)) => gui.exec(App.setColor(fullcolorCell, r, g, b)) >> show(fullcolorCell)
                      }
                }
    yield Ui(window, box, hint, b1, b2, imageBox, p, color)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.window.closeRequested, ui.color.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      s <- gui.exec((fullcolorCell.toRgb, box.core.color, imageBox.core.image.map(i => (i.w, i.h, i.depth))))
      _ <- Check(s._1 == (145, 159, 170) && s._2 == fullcolorCell, s.toString)
      _ <- Check(s._3.contains((width, height, 3)), s"image ${s._3}")
      // the gray ramp: darkest on the left, lightest on the right
      lr <- gui.exec((Support.pixel(p.core, 0, 60)._1, Support.pixel(p.core, 23, 60)._1))
      _ <- Check(lr._1 < 30 && lr._2 > 220, s"gray ramp from ${lr._1} to ${lr._2}")
      // fl_color_chooser(): once the dialog is up, set its color and press OK
      // (fl_show_colormap() isn't tested: only a click or a key ends it)
      title <- Ref[IO].of("")
      answer = gui.exec {
                 App.modal.map { w =>
                   val t = w.label
                   w.child(0).collect { case cc: fltk.ColorChooser => cc.setRgb(10, 20, 30) }
                   w.child(2).foreach(_.doCallback()) // OK
                   t
                 }
               }.flatMap {
                 case Some(t) => title.set(t).as(true)
                 case None    => IO.sleep(10.millis).as(false)
               }.iterateUntil(identity)
      c <- IO.both(color.after(b2.click), answer).timeout(10.seconds).map(_._1) // runs the dialog until OK
      t <- title.get
      _ <- Check(t == "New color:", s"dialog title '$t'")
      s <- gui.exec((box.core.color, fullcolorCell.toRgb, hint.core.labelColor, Color.Black.contrast(fullcolorCell)))
      _ <- Check(c == fullcolorCell && s._1 == fullcolorCell && s._2 == (10, 20, 30), s"color is ${s._2}")
      _ <- Check(s._3 == s._4)
      _ <- Check(s._3 != Color.Black, "dark background: the hint should switch to a light color")
    yield ()
