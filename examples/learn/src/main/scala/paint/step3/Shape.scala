// Paint, step 3 of the scala-native-fltk tutorial (docs/manual/tutorial-paint.md). CC0-1.0: copy freely.

package paint.step3

import fltk.*

enum Tool:
  case Pen, Line, Rectangle, Ellipse

/** A shape: the tool that made it and the points of the drag, relative to
  * the canvas. A pen keeps every point; the others only need the first and
  * the last, the corners of the box they fit in.
  */
final case class Shape(tool: Tool, points: Vector[(Int, Int)]):
  /** The same shape, with the mouse now at (x, y). */
  def to(x: Int, y: Int): Shape =
    if tool == Tool.Pen then copy(points = points :+ (x, y)) else copy(points = Vector(points.head, (x, y)))

  /** Draws it on a canvas whose corner is at (ox, oy). */
  def draw(ox: Int, oy: Int): Unit =
    val ((x1, y1), (x2, y2)) = (points.head, points.last)
    val (left, top, w, h) = (ox + (x1 min x2), oy + (y1 min y2), (x2 - x1).abs + 1, (y2 - y1).abs + 1)
    tool match
      case Tool.Pen =>
        if points.size == 1 then Draw.line(ox + x1, oy + y1, ox + x1, oy + y1) // a click: a dot
        for ((a, b), (c, d)) <- points.zip(points.tail) do Draw.line(ox + a, oy + b, ox + c, oy + d)
      case Tool.Line      => Draw.line(ox + x1, oy + y1, ox + x2, oy + y2)
      case Tool.Rectangle => Draw.rect(left, top, w, h)
      case Tool.Ellipse   => Draw.arc(left, top, w, h, 0, 360)
