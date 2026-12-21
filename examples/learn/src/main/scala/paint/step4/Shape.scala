// Paint, step 4 of the scala-native-fltk tutorial (docs/manual/tutorial-paint.md). CC0-1.0: copy freely.

package paint.step4

import fltk.*

enum Tool:
  case Pen, Line, Rectangle, Ellipse, Eraser

/** A shape: the tool that made it, the points of the drag (relative to the
  * canvas), its colour and its line width. A pen or an eraser keeps every
  * point; the others only need the first and the last.
  */
final case class Shape(tool: Tool, points: Vector[(Int, Int)], color: Color = Color.Black, width: Int = 3):
  /** The same shape, with the mouse now at (x, y). */
  def to(x: Int, y: Int): Shape =
    if tool == Tool.Pen || tool == Tool.Eraser then copy(points = points :+ (x, y)) else copy(points = Vector(points.head, (x, y)))

  /** Draws it on a canvas whose corner is at (ox, oy). */
  def draw(ox: Int, oy: Int): Unit =
    val ((x1, y1), (x2, y2)) = (points.head, points.last)
    val (left, top, w, h) = (ox + (x1 min x2), oy + (y1 min y2), (x2 - x1).abs + 1, (y2 - y1).abs + 1)
    // Each shape sets its own colour and width: the line style is global.
    Draw.setDrawColor(if tool == Tool.Eraser then Color.White else color)
    Draw.setLineStyle(LineStyle.Solid | LineStyle.CapRound | LineStyle.JoinRound, width)
    tool match
      case Tool.Pen | Tool.Eraser =>
        if points.size == 1 then Draw.line(ox + x1, oy + y1, ox + x1, oy + y1) // a click: a dot
        for ((a, b), (c, d)) <- points.zip(points.tail) do Draw.line(ox + a, oy + b, ox + c, oy + d)
      case Tool.Line      => Draw.line(ox + x1, oy + y1, ox + x2, oy + y2)
      case Tool.Rectangle => Draw.rect(left, top, w, h)
      case Tool.Ellipse   => Draw.arc(left, top, w, h, 0, 360)
