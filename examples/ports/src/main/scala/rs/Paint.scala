// Ported from fltk-rs `fltk/examples/paint.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/paint.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/ports/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import scala.util.Using

import fltk.*

/** fltk-rs examples/paint.rs: drawing with the mouse into an ImageSurface
  * that a frame shows.
  *
  * Differences: mouse coordinates are made relative to the frame (Rust draws
  * at window coordinates, 5 px off); the image taken from the surface on
  * each draw is closed (Rust drops it); the surface is closed with the frame.
  */
object Paint:
  final class Canvas(w: Int, h: Int) extends WidgetWrapper[Frame]:
    val widget: Frame = Frame().withSize(w, h).centerOfParent()
    widget.color = Color.White
    widget.box = BoxType.DownBox

    val surf = ImageSurface(widget.w, widget.h)
    surf.drawing(Draw.rectfWithColor(0, 0, w, h, Color.White))
    widget.onDelete(() => surf.close())

    widget.draw { f =>
      Using.resource(surf.image())(_.draw(f.x, f.y, f.w, f.h))
    }

    private var (x, y) = (0, 0)
    /** A red dot at (px, py), frame coordinates. */
    def dot(px: Int, py: Int): Unit =
      surf.drawing {
        Draw.setDrawColor(Color.Red)
        Draw.setLineStyle(LineStyle.Solid, 3)
        Draw.point(px, py)
        Draw.setLineStyle(LineStyle.Solid, 0)
      }
      x = px; y = py
      widget.redraw()
    /** A red line from the last point to (px, py). */
    def lineTo(px: Int, py: Int): Unit =
      surf.drawing {
        Draw.setDrawColor(Color.Red)
        Draw.setLineStyle(LineStyle.Solid, 3)
        Draw.line(x, y, px, py)
        Draw.setLineStyle(LineStyle.Solid, 0)
      }
      x = px; y = py
      widget.redraw()

    widget.handle { (f, ev) =>
      ev match
        case Event.Push => dot(App.eventX - f.x, App.eventY - f.y); true
        case Event.Drag => lineTo(App.eventX - f.x, App.eventY - f.y); true
        case _          => false
    }

  val Width  = 800
  val Height = 600

  def main(args: Array[String]): Unit =
    App.setScheme(Scheme.Gtk)
    val wind = Window().withSize(Width, Height).withLabel("RustyPainter")
    Canvas(Width - 10, Height - 10)
    wind.end()
    wind.show()
    App.run()
