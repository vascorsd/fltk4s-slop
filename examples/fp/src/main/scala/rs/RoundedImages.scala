// Ported from fltk-rs `fltk/examples/rounded_images.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/rounded_images.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/RoundedImages.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}
import scala.util.Using

import fltk.{App, ColorDepth, RgbImage, SharedImage, SvgImage}
import fltk.effect.*
import harness.Check

/** fltk-rs examples/rounded_images.rs: an image converted to each colour
  * depth, drawn with an SVG ring on top that rounds its corners. The boxes
  * are custom-drawn widgets (draw hooks, GUI-thread code); the program around
  * them is a resource. Each converted image is closed with its frame, the
  * SVG built on each draw after drawing.
  */
object RoundedImages extends harness.FpExample:
  def name    = "rs/rounded_images"
  def mirrors = Some("examples/upstream/src/main/scala/rs/RoundedImages.scala")

  /** A frame drawing `image` with its corners rounded. GUI thread. */
  private def roundImageBox(radius: Int, image: RgbImage): fltk.Frame =
    val widget = fltk.Frame(0, 0, radius * 2, radius * 2)
    widget.box = BoxType.FlatBox
    widget.onDelete(() => image.close())
    widget.draw { f =>
      image.scale(f.w, f.h, proportional = false, canExpand = true)
      image.draw(f.x, f.y, f.w, f.h)
      val (r, g, b) = f.color.toRgb
      val s = s"""<?xml version='1.0' encoding='UTF-8' standalone='no'?>
              <svg width='${f.w}' height='${f.h}'>
                <rect x='${-f.w / 2}' y='${-f.w / 2}' rx='${f.w}' ry='${f.w}'
                    width='${f.w + f.w}' height='${f.h + f.w}'
                    fill='none' stroke='rgb($r, $g, $b)' stroke-width='${f.w}' />
              </svg>"""
      Using.resource(SvgImage.fromData(s))(_.draw(f.x, f.y, f.w, f.h))
    }
    widget

  final case class Ui(win: Window, boxes: Seq[Frame])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _     <- Resource.eval(gui.exec { App.setScheme(Scheme.Gleam); App.setBackground(0, 0, 0) })
      built <- PortKit.built(gui) {
                 val image = Using.resource(SharedImage.load(PortKit.asset("calc2.jpg")))(_.toRgb)
                 val wind  = fltk.Window(100, 100, 800, 400, "Hello from rust")
                 // a row with a 5 px gap, like Rust's Flex::default()
                 val row   = fltk.Flex().withSize(800, 200).centerOfParent()
                 val boxes = for i <- 1 to 4 yield roundImageBox(100, image.convert(ColorDepth.fromCode(i)))
                 row.end()
                 wind.end()
                 image.close()
                 (wind, boxes.map(gui.wrap))
               }
      (win, boxes) = built
      _     <- Resource.eval(win.show)
    yield Ui(win, boxes)

  def awaitDone(ui: Ui): IO[Unit] = ui.win.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    for
      ws <- gui.exec(ui.boxes.map(_.core.w))
      _  <- Check(ws.forall(_ > 0), s"box widths $ws")
      // each box drew its own depth: the picture's red "CE" key (at (36, 76)
      // of a box) is gray in the gray (depth 1) box and red in the RGB (depth 3) one
      r  <- gui.exec(PortKit.render(ui.boxes(0).core))
      (px, w, _) = r
      (cr, cg, cb) = PortKit.at(px, w, 36, 76)
      _  <- Check(cr == cg && cg == cb && cr < 150, s"gray box: the red key is ($cr, $cg, $cb)")
      c  <- gui.exec(PortKit.render(ui.boxes(2).core))
      (r2, g2, b2) = PortKit.at(c._1, c._2, 36, 76)
      _  <- Check(r2 > 150 && g2 < 80 && b2 < 80, s"RGB box: the red key is ($r2, $g2, $b2)")
      // the corners are covered by the ring (the frame's near-black colour: FLTK maps background(0, 0, 0) to (1, 1, 1))
      _  <- Check(px.take(3).forall(b => (b & 0xff) <= 8), s"corner pixel is ${px.take(3).toList}")
    yield ()
