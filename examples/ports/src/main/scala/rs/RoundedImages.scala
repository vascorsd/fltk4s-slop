// Ported from fltk-rs `fltk/examples/rounded_images.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/rounded_images.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/ports/licenses/fltk-rs-MIT.txt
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
object RoundedImages:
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

  def main(args: Array[String]): Unit =
    App.setScheme(Scheme.Gleam)
    App.setBackground(0, 0, 0)
    val image = Using.resource(SharedImage.load("assets/calc2.jpg"))(_.toRgb)

    val wind = Window(100, 100, 800, 400, "Hello from rust")
    val row  = Flex().withSize(800, 200).centerOfParent() // a row with a 5 px gap, like Rust's Flex::default()
    for i <- 1 to 4 do RoundImageBox(100, image.convert(ColorDepth.fromCode(i)))
    row.end()
    wind.end()
    image.close()
    wind.show()
    App.run()
