// Ported from fltk-rs `fltk/examples/rounded_images.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/rounded_images.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import scala.util.Using

import fltk.*

/** fltk-rs examples/rounded_images.rs: an image converted to each colour
  * depth, drawn with an SVG ring on top that rounds its corners. The SVG
  * built on each draw is closed after drawing (Rust drops it), and each
  * converted image is closed with its frame.
  */
object RoundedImages extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/rounded_images.rs")

  final class RoundImageBox(radius: Int, image: RgbImage) extends WidgetWrapper[Frame]:
    val widget: Frame = Frame(0, 0, radius * 2, radius * 2)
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

  private var boxes: Seq[RoundImageBox] = Nil

  def run(): Unit =
    App.setScheme(Scheme.Gleam)
    App.setBackground(0, 0, 0)
    val image = Using.resource(SharedImage.load(harness.Assets("calc2.jpg")))(_.toRgb)

    val wind = Window(100, 100, 800, 400, "Hello from rust")
    val row  = Flex().withSize(800, 200).centerOfParent() // a row with a 5 px gap, like Rust's Flex::default()
    boxes = for i <- 1 to 4 yield RoundImageBox(100, image.convert(ColorDepth.fromCode(i)))
    row.end()
    wind.end()
    image.close()
    wind.show()
    App.run()

  /** Box `f` drawn offscreen: its RGB bytes, and the image's width. */
  private def render(f: Frame): (Array[Byte], Int) =
    Using.resource(ImageSurface(f.w, f.h)) { surf =>
      surf.draw(f)
      Using.resource(surf.image())(img => (img.toRgbData, img.w))
    }

  private def at(px: Array[Byte], w: Int, x: Int, y: Int): (Int, Int, Int) =
    val i = (y * w + x) * 3
    (px(i) & 0xff, px(i + 1) & 0xff, px(i + 2) & 0xff)

  override def selfTest(): Unit =
    assert(boxes.map(_.widget.w).forall(_ > 0), s"box widths ${boxes.map(_.widget.w)}")
    // each box drew its own depth: the picture's red "CE" key (at (36, 76) of
    // a box) is gray in the gray (depth 1) box and red in the RGB (depth 3) one
    val (gray, gw) = render(boxes(0).widget)
    val (r, g, b)  = at(gray, gw, 36, 76)
    assert(r == g && g == b && r < 150, s"gray box: the red key is ($r, $g, $b)")
    val (rgb, cw)   = render(boxes(2).widget)
    val (r2, g2, b2) = at(rgb, cw, 36, 76)
    assert(r2 > 150 && g2 < 80 && b2 < 80, s"RGB box: the red key is ($r2, $g2, $b2)")
    // the corners are covered by the ring (the frame's near-black colour: FLTK maps background(0, 0, 0) to (1, 1, 1))
    assert(gray.take(3).forall(b => (b & 0xff) <= 8), s"corner pixel is ${gray.take(3).toList}")
