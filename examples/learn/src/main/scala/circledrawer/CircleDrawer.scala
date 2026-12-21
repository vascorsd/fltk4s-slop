// The 7GUIs Circle Drawer, for the scala-native-fltk tutorial (docs/manual/tutorial-7guis.md).
// Written from the task's description (https://eugenkiss.github.io/7guis/tasks/). CC0-1.0: copy freely.

package circledrawer

import fltk.*

/** The 7GUIs Circle Drawer. A left click on an empty spot of the canvas adds a
  * circle; the circle under the mouse is filled; a right click on it offers to
  * change its diameter with a slider. Undo and Redo walk the history.
  *
  * The window is a class so that what a click does is a method: the event
  * handler only turns events into calls of `click`, `hover` and `adjust`.
  */
final class CircleDrawer:
  var circles = Circles()
  /** The circle under the mouse, drawn filled. */
  var selected: Option[Int] = None
  /** While its diameter is being adjusted, a circle stays filled. */
  private var adjusting = false

  val window = Window(400, 340, "Circle Drawer")
  val undo   = Button(110, 10, 80, 30, "Undo")
  val redo   = Button(210, 10, 80, 30, "Redo")
  val canvas = Frame(10, 50, 380, 280)
  canvas.box = BoxType.DownBox
  canvas.color = Color.White
  window.end()

  undo.setCallback(_ => change(circles.undo))
  redo.setCallback(_ => change(circles.redo))
  change(circles)

  // The box first (FLTK draws it), then the circles, clipped to its inside.
  canvas.draw { c =>
    Draw.clipped(c.x + 2, c.y + 2, c.w - 4, c.h - 4) {
      for (circle, i) <- circles.all.zipWithIndex do
        val d      = circle.diameter
        val (x, y) = (c.x + circle.x - d / 2, c.y + circle.y - d / 2)
        if selected.contains(i) then
          Draw.setDrawColor(Color.Dark1)
          Draw.pie(x, y, d, d, 0, 360)
        Draw.setDrawColor(Color.Black)
        Draw.arc(x, y, d, d, 0, 360)
    }
  }

  // Positions relative to the canvas. Returning true from Enter asks FLTK
  // for the Move events that follow.
  canvas.handle { (c, event) =>
    val (x, y) = (App.eventX - c.x, App.eventY - c.y)
    event match
      case Event.Enter | Event.Move   => hover(x, y); true
      case Event.Leave                => hover(-1, -1); true
      case Event.Push if App.eventButton == 1 => click(x, y); true // left button
      case Event.Push if App.eventButton == 3 =>                   // right button
        for i <- selected do
          val menu = MenuItem("Adjust diameter...")
          try if menu.popup(App.eventX, App.eventY).isDefined then adjust(i)
          finally menu.close()
        true
      case _ => false
  }

  /** The circles become `next`: after Undo, Redo or a change. */
  private def change(next: Circles): Unit =
    circles = next
    selected = selected.filter(_ < circles.all.size)
    undo.active = circles.canUndo
    redo.active = circles.canRedo
    canvas.redraw()

  /** The mouse is at (x, y): fill the circle under it. */
  def hover(x: Int, y: Int): Unit =
    val under = circles.at(x, y)
    if !adjusting && under != selected then
      selected = under
      canvas.redraw()

  /** A left click at (x, y): a new circle, unless one is already there. */
  def click(x: Int, y: Int): Unit =
    if circles.at(x, y).isEmpty then
      change(circles.add(Circle(x, y, 30)))
      selected = circles.at(x, y)

  /** A window with a slider for circle `i`'s diameter. The circle follows the
    * slider; closing the window makes the last diameter one step of history.
    * It's modal: the main window ignores clicks until it's closed, and the
    * mouse leaving the canvas for it doesn't unfill the circle.
    */
  def adjust(i: Int): Window =
    val before = circles.all
    val circle = circles.all(i)
    adjusting = true
    selected = Some(i)
    val dialog = Window(320, 90, "Adjust diameter")
    Frame(10, 10, 300, 25, s"Adjust the diameter of the circle at (${circle.x}, ${circle.y}).")
    val slider = HorValueSlider(10, 45, 300, 25)
    slider.minimum = 4
    slider.maximum = 200
    slider.step = 1
    slider.value = circle.diameter
    slider.setCallback(s => change(circles.resize(i, s.value.toInt)))
    dialog.end()
    dialog.setCallback { d =>
      adjusting = false
      change(circles.commit(before))
      d.hide()
      d.delete()
    }
    dialog.makeModal(true)
    dialog.show()
    dialog

object CircleDrawer:
  def main(args: Array[String]): Unit =
    CircleDrawer().window.show()
    App.run()
