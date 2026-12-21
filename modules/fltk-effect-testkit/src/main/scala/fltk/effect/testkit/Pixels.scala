package fltk.effect.testkit

import cats.effect.IO
import scala.util.Using

import fltk.effect.Widget

/** A widget drawn offscreen: RGB bytes, 3 per pixel, row by row. */
final case class Rendered(rgb: Array[Byte], w: Int, h: Int):
  /** The colour of pixel (x, y), as (red, green, blue), 0 to 255. */
  def at(x: Int, y: Int): (Int, Int, Int) =
    require(x >= 0 && x < w && y >= 0 && y < h, s"($x, $y) is outside $w x $h")
    val i = (y * w + x) * 3
    (rgb(i) & 0xff, rgb(i + 1) & 0xff, rgb(i + 2) & 0xff)

/** What a widget draws, read back: FLTK draws it into an offscreen image
  * (`ImageSurface`), as it would on screen, without a window manager or a
  * screenshot. Focus and the widget under the mouse change what's drawn (a
  * focus box, hover colours): clear them first if the test needs to.
  */
object Pixels:
  /** `w` drawn offscreen. GUI thread (core code, inside `exec`). */
  def render(w: fltk.Widget): Rendered =
    Using.resource(fltk.ImageSurface(w.w, w.h)) { surf =>
      surf.draw(w)
      Using.resource(surf.image())(img => Rendered(img.toRgbData, img.w, img.h))
    }

  /** `w` drawn offscreen, from any fiber. */
  def of(w: Widget[? <: fltk.Widget]): IO[Rendered] = w.exec(render)
